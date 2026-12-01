package com.example.careercontactapi.JobMatchingManagement.businesslayer;

import com.example.careercontactapi.ResumeFeedbackManagement.businesslayer.ResumeDocument;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

/**
 * Ranks job postings against a resume with the Google Gemini API.
 * Uses the same GEMINI_API_KEY and GEMINI_MODEL settings as resume feedback.
 * The prompt is in resources/prompts/job-matching.txt; see docs/API.md.
 */
@Component
public class GeminiJobMatchGenerator implements JobMatchGenerator {

    private static final Logger log = LoggerFactory.getLogger(GeminiJobMatchGenerator.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final ObjectReader STRICT = MAPPER.reader()
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String NOT_CONFIGURED = "AI job matching is not configured on this server";

    static final String PROMPT = loadPrompt();

    private final String apiKey;
    private final String model;
    private final String baseUrl;
    private final HttpClient http;
    private final Duration requestTimeout;

    @Autowired
    public GeminiJobMatchGenerator(
            @Value("${ai.gemini.api-key:${GEMINI_API_KEY:}}") String apiKey,
            @Value("${ai.gemini.model:${GEMINI_MODEL:gemini-3.8-flash}}") String model,
            @Value("${ai.gemini.base-url:https://generativelanguage.googleapis.com/v1beta}") String baseUrl
    ) {
        this(apiKey, model, baseUrl, Duration.ofSeconds(60));
    }

    GeminiJobMatchGenerator(String apiKey, String model, String baseUrl, Duration requestTimeout) {
        this.apiKey = apiKey == null ? "" : apiKey.strip();
        this.model = model == null ? "" : model.strip();
        this.baseUrl = baseUrl == null ? "" : baseUrl.strip().replaceAll("/+$", "");
        this.requestTimeout = requestTimeout;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    @Override
    public List<RankedJob> rank(JobMatchRequest request) {
        if (apiKey.isEmpty() || !model.matches("[A-Za-z0-9._-]+") || baseUrl.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, NOT_CONFIGURED);
        }

        HttpRequest httpRequest;
        try {
            httpRequest = HttpRequest.newBuilder(URI.create(baseUrl + "/models/" + model + ":generateContent"))
                    .timeout(requestTimeout)
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody(request), StandardCharsets.UTF_8))
                    .build();
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, NOT_CONFIGURED);
        }

        HttpResponse<String> response;
        try {
            response = http.send(httpRequest, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT, "The AI service took too long to respond");
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The AI service could not be reached");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The AI request was interrupted");
        }

        int status = response.statusCode();
        if (status / 100 != 2) {
            log.warn("AI job matching request was rejected by the provider with HTTP {}", status);
            if (status == 429) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "The AI service is busy. Try again shortly");
            }
            boolean keyRejected = status == 401 || status == 403
                    || (status == 400 && response.body() != null && response.body().contains("API_KEY_INVALID"));
            if (keyRejected) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, NOT_CONFIGURED);
            }
            throw unexpectedFormat();
        }
        return parseMatches(response.body());
    }

    static String requestBody(JobMatchRequest request) {
        return requestBody(request, HexFormat.of().formatHex(randomBytes()));
    }

    /** Instructions go in system_instruction; the user turn only carries data inside random markers. */
    static String requestBody(JobMatchRequest request, String marker) {
        ObjectNode root = MAPPER.createObjectNode();
        root.putObject("system_instruction").putArray("parts").addObject()
                .put("text", PROMPT.replace("{marker}", marker));

        ArrayNode parts = root.putArray("contents").addObject().put("role", "user").putArray("parts");
        ResumeDocument resume = request.resume();
        if (resume.isPdf()) {
            ObjectNode inlineData = parts.addObject().putObject("inline_data");
            inlineData.put("mime_type", "application/pdf");
            inlineData.put("data", Base64.getEncoder().encodeToString(resume.pdf()));
        } else {
            parts.addObject().put("text", block("resume", marker, resume.text()));
        }

        ArrayNode jobs = MAPPER.createArrayNode();
        for (JobMatchCandidate job : request.jobs()) {
            jobs.add(MAPPER.valueToTree(job));
        }
        parts.addObject().put("text", block("interests", marker, String.join("\n", request.interests())));
        parts.addObject().put("text", block("jobs", marker, jobs.toString()));

        ObjectNode config = root.putObject("generation_config");
        config.put("response_mime_type", "application/json");
        config.set("response_schema", responseSchema());
        return root.toString();
    }

    static List<RankedJob> parseMatches(String responseBody) {
        JsonNode root;
        try {
            root = MAPPER.readTree(responseBody == null ? "" : responseBody);
        } catch (JsonProcessingException e) {
            throw unexpectedFormat();
        }
        if (root == null) {
            throw unexpectedFormat();
        }

        StringBuilder reply = new StringBuilder();
        for (JsonNode part : root.path("candidates").path(0).path("content").path("parts")) {
            if (!part.path("thought").asBoolean(false)) {
                reply.append(part.path("text").asText(""));
            }
        }

        JsonNode result;
        try {
            result = STRICT.readTree(withoutCodeFence(reply.toString().strip()));
        } catch (JsonProcessingException e) {
            throw unexpectedFormat();
        }
        if (result == null || !result.isObject() || !result.path("matches").isArray()) {
            throw unexpectedFormat();
        }

        List<RankedJob> ranked = new ArrayList<>();
        for (JsonNode match : result.path("matches")) {
            if (!match.path("jobId").canConvertToInt() || !match.path("jobId").isIntegralNumber()
                    || !match.path("score").isNumber() || !match.path("reasons").isArray()) {
                continue; // The service drops anything it cannot check against the postings sent.
            }
            List<String> reasons = new ArrayList<>();
            match.path("reasons").forEach(reason -> {
                if (reason.isTextual()) {
                    reasons.add(reason.asText());
                }
            });
            ranked.add(new RankedJob(match.path("jobId").asInt(), (int) Math.round(match.path("score").asDouble()), reasons));
        }
        return ranked;
    }

    private static String block(String name, String marker, String content) {
        return "<" + name + "-" + marker + ">\n" + content + "\n</" + name + "-" + marker + ">";
    }

    private static ObjectNode responseSchema() {
        ObjectNode schema = MAPPER.createObjectNode().put("type", "OBJECT");
        ObjectNode match = schema.putObject("properties").putObject("matches")
                .put("type", "ARRAY").putObject("items").put("type", "OBJECT");
        ObjectNode properties = match.putObject("properties");
        properties.putObject("jobId").put("type", "INTEGER");
        properties.putObject("score").put("type", "INTEGER");
        properties.putObject("reasons").put("type", "ARRAY").putObject("items").put("type", "STRING");
        match.putArray("required").add("jobId").add("score").add("reasons");
        schema.putArray("required").add("matches");
        return schema;
    }

    private static String withoutCodeFence(String text) {
        if (text.startsWith("```") && text.endsWith("```") && text.length() > 6) {
            String inner = text.substring(3, text.length() - 3);
            return inner.startsWith("json") ? inner.substring(4).strip() : inner.strip();
        }
        return text;
    }

    private static byte[] randomBytes() {
        byte[] bytes = new byte[12];
        RANDOM.nextBytes(bytes);
        return bytes;
    }

    private static String loadPrompt() {
        try (InputStream in = GeminiJobMatchGenerator.class.getResourceAsStream("/prompts/job-matching.txt")) {
            if (in == null) {
                throw new IllegalStateException("Missing prompts/job-matching.txt");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ResponseStatusException unexpectedFormat() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The AI service returned matches in an unexpected format");
    }
}
