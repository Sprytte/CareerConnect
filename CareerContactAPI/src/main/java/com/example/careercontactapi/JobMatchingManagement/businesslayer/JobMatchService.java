package com.example.careercontactapi.JobMatchingManagement.businesslayer;

import com.example.careercontactapi.JobApplicationManagement.datalayer.JobApplication;
import com.example.careercontactapi.JobApplicationManagement.datalayer.JobApplicationRepository;
import com.example.careercontactapi.JobMatchingManagement.presentationlayer.JobMatchItemModel;
import com.example.careercontactapi.JobMatchingManagement.presentationlayer.JobMatchResponseModel;
import com.example.careercontactapi.JobPostingManagement.datalayer.JobPosting;
import com.example.careercontactapi.JobPostingManagement.datalayer.JobPostingRepository;
import com.example.careercontactapi.JobPostingManagement.presentationlayer.JobPostingResponseModel;
import com.example.careercontactapi.ResumeFeedbackManagement.businesslayer.ResumeDocument;
import com.example.careercontactapi.ResumeFeedbackManagement.businesslayer.ResumeFeedbackService;
import com.example.careercontactapi.ResumeManagement.businesslayer.ResumeService;
import com.example.careercontactapi.ResumeManagement.presentationlayer.ResumeResponseModel;
import com.example.careercontactapi.SavedJobManagement.datalayer.SavedJob;
import com.example.careercontactapi.SavedJobManagement.datalayer.SavedJobRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Task 16.1: ranks the open postings the user has not applied to against one
 * of their saved resumes. Only postings that were sent to the AI service can
 * come back as matches.
 */
@Service
public class JobMatchService {

    static final int MAX_CANDIDATES = 40;
    static final int MAX_MATCHES = 5;
    static final int MAX_INTERESTS = 10;
    static final int MAX_DESCRIPTION_CHARS = 600;
    static final int MAX_REASONS = 3;
    static final int MAX_REASON_CHARS = 300;

    private final JobMatchGenerator generator;
    private final ResumeFeedbackService resumes;
    private final ResumeService savedResumes;
    private final JobPostingRepository postings;
    private final JobApplicationRepository applications;
    private final SavedJobRepository savedJobs;

    public JobMatchService(
            JobMatchGenerator generator,
            ResumeFeedbackService resumes,
            ResumeService savedResumes,
            JobPostingRepository postings,
            JobApplicationRepository applications,
            SavedJobRepository savedJobs
    ) {
        this.generator = generator;
        this.resumes = resumes;
        this.savedResumes = savedResumes;
        this.postings = postings;
        this.applications = applications;
        this.savedJobs = savedJobs;
    }

    /** resumeId is optional; without it the user's default CV is used. */
    public JobMatchResponseModel findMatches(String userId, Integer resumeId) {
        Integer chosen = resumeId != null ? resumeId : defaultResumeId(userId);
        ResumeDocument resume = resumes.loadSavedResume(userId, chosen);

        List<JobPosting> allPostings = postings.findAll();
        Map<Integer, JobPosting> byId = new LinkedHashMap<>();
        allPostings.forEach(posting -> byId.put(posting.getId(), posting));

        Set<Integer> appliedIds = new LinkedHashSet<>();
        List<String> interests = new ArrayList<>();
        for (JobApplication application : applications.findAllByUserIdOrderByAppliedAtDescIdDesc(userId)) {
            appliedIds.add(application.getJobPostingId());
            addInterest(interests, byId.get(application.getJobPostingId()));
        }
        for (SavedJob saved : savedJobs.findAllByUserIdOrderBySavedAtDescIdDesc(userId)) {
            addInterest(interests, byId.get(saved.getJobPostingId()));
        }

        LocalDateTime now = LocalDateTime.now();
        Map<Integer, JobPosting> candidates = new LinkedHashMap<>();
        allPostings.stream()
                .filter(posting -> isOpen(posting, now) && !appliedIds.contains(posting.getId()))
                .sorted(Comparator.comparing(JobPosting::getDateCreated,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(MAX_CANDIDATES)
                .forEach(posting -> candidates.put(posting.getId(), posting));

        if (candidates.isEmpty()) {
            // Nothing to rank, so the resume is not sent anywhere.
            return new JobMatchResponseModel(resume.fileName(), 0, List.of());
        }

        List<JobMatchCandidate> jobs = candidates.values().stream().map(JobMatchService::toCandidate).toList();
        List<RankedJob> ranked = generator.rank(new JobMatchRequest(resume, List.copyOf(interests), jobs));
        return new JobMatchResponseModel(resume.fileName(), jobs.size(), keepValid(ranked, candidates));
    }

    /** The default CV is the user's most recently uploaded PDF or DOCX resume. */
    Integer defaultResumeId(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return savedResumes.getResumesForUser(userId).stream()
                .filter(resume -> resume.fileName() != null
                        && resume.fileName().toLowerCase(Locale.ROOT).matches(".*\\.(pdf|docx)"))
                .max(Comparator.comparing(ResumeResponseModel::uploadedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(ResumeResponseModel::id, Comparator.nullsFirst(Comparator.naturalOrder())))
                .map(ResumeResponseModel::id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Upload a PDF or DOCX resume to get job matches"));
    }

    /** Drops ids that were not sent, duplicates and matches without reasons; best score first. */
    static List<JobMatchItemModel> keepValid(List<RankedJob> ranked, Map<Integer, JobPosting> candidates) {
        Map<Integer, JobMatchItemModel> kept = new LinkedHashMap<>();
        for (RankedJob match : ranked == null ? List.<RankedJob>of() : ranked) {
            JobPosting posting = candidates.get(match.jobId());
            List<String> reasons = cleanReasons(match.reasons());
            if (posting == null || kept.containsKey(match.jobId()) || reasons.isEmpty()) {
                continue;
            }
            int score = Math.max(0, Math.min(100, match.score()));
            kept.put(match.jobId(), new JobMatchItemModel(toResponse(posting), score, reasons));
        }
        return kept.values().stream()
                .sorted(Comparator.comparingInt(JobMatchItemModel::score).reversed())
                .limit(MAX_MATCHES)
                .toList();
    }

    static boolean isOpen(JobPosting posting, LocalDateTime now) {
        return !posting.isArchived() && (posting.getDeadline() == null || now.isBefore(posting.getDeadline()));
    }

    private static void addInterest(List<String> interests, JobPosting posting) {
        if (posting == null || posting.getJobName() == null || interests.size() >= MAX_INTERESTS) {
            return;
        }
        String title = posting.getJobName().strip();
        if (!title.isEmpty() && !interests.contains(title)) {
            interests.add(title);
        }
    }

    private static List<String> cleanReasons(List<String> reasons) {
        if (reasons == null) {
            return List.of();
        }
        return reasons.stream()
                .filter(reason -> reason != null && !reason.isBlank())
                .map(reason -> limit(reason, MAX_REASON_CHARS))
                .limit(MAX_REASONS)
                .toList();
    }

    private static JobMatchCandidate toCandidate(JobPosting posting) {
        return new JobMatchCandidate(
                posting.getId(),
                text(posting.getJobName()),
                text(posting.getCompany()),
                text(posting.getLocation()),
                text(posting.getCategory()),
                limit(posting.getDescription(), MAX_DESCRIPTION_CHARS)
        );
    }

    private static JobPostingResponseModel toResponse(JobPosting posting) {
        return JobPostingResponseModel.builder()
                .id(posting.getId())
                .userId(posting.getUserId())
                .jobName(posting.getJobName())
                .company(posting.getCompany())
                .description(posting.getDescription())
                .location(posting.getLocation())
                .category(posting.getCategory())
                .salary(posting.getSalary())
                .dateCreated(posting.getDateCreated())
                .deadline(posting.getDeadline())
                .archived(posting.isArchived())
                .build();
    }

    private static String text(String value) {
        return value == null ? "" : value.strip();
    }

    private static String limit(String value, int maxChars) {
        String trimmed = text(value);
        return trimmed.length() > maxChars ? trimmed.substring(0, maxChars).strip() : trimmed;
    }
}
