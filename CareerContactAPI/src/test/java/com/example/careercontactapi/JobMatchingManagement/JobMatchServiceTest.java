package com.example.careercontactapi.JobMatchingManagement;

import com.example.careercontactapi.JobApplicationManagement.datalayer.JobApplication;
import com.example.careercontactapi.JobApplicationManagement.datalayer.JobApplicationRepository;
import com.example.careercontactapi.JobMatchingManagement.businesslayer.JobMatchRequest;
import com.example.careercontactapi.JobMatchingManagement.businesslayer.JobMatchService;
import com.example.careercontactapi.JobMatchingManagement.businesslayer.RankedJob;
import com.example.careercontactapi.JobPostingManagement.datalayer.JobPosting;
import com.example.careercontactapi.JobPostingManagement.datalayer.JobPostingRepository;
import com.example.careercontactapi.ResumeFeedbackManagement.businesslayer.ResumeDocument;
import com.example.careercontactapi.ResumeFeedbackManagement.businesslayer.ResumeFeedbackService;
import com.example.careercontactapi.ResumeManagement.businesslayer.ResumeService;
import com.example.careercontactapi.ResumeManagement.presentationlayer.ResumeResponseModel;
import com.example.careercontactapi.SavedJobManagement.datalayer.SavedJob;
import com.example.careercontactapi.SavedJobManagement.datalayer.SavedJobRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Task 16.1: which CV and postings are sent, and which ranked postings are kept. */
class JobMatchServiceTest {

    private static final String USER = "user|one";
    private static final ResumeDocument RESUME = ResumeDocument.ofText("resume.docx", "Java developer, Spring Boot, SQL");

    private final JobPostingRepository postings = mock(JobPostingRepository.class);
    private final JobApplicationRepository applications = mock(JobApplicationRepository.class);
    private final SavedJobRepository savedJobs = mock(SavedJobRepository.class);
    private final ResumeService savedResumes = mock(ResumeService.class);
    private final List<Integer> loadedResumeIds = new ArrayList<>();
    private final AtomicReference<JobMatchRequest> sent = new AtomicReference<>();
    private List<RankedJob> reply = List.of();

    /** Stands in for the saved-resume lookup; resume 404 belongs to someone else. */
    private final ResumeFeedbackService resumes = new ResumeFeedbackService(null) {
        @Override
        public ResumeDocument loadSavedResume(String userId, Integer resumeId) {
            loadedResumeIds.add(resumeId);
            if (resumeId == 404) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found");
            }
            return RESUME;
        }
    };

    private JobMatchService service() {
        when(applications.findAllByUserIdOrderByAppliedAtDescIdDesc(USER)).thenReturn(List.of());
        when(savedJobs.findAllByUserIdOrderBySavedAtDescIdDesc(USER)).thenReturn(List.of());
        return new JobMatchService(request -> {
            sent.set(request);
            return reply;
        }, resumes, savedResumes, postings, applications, savedJobs);
    }

    private static JobPosting posting(int id, String title, LocalDateTime deadline, boolean archived) {
        JobPosting posting = new JobPosting();
        posting.setId(id);
        posting.setUserId("recruiter|one");
        posting.setJobName(title);
        posting.setCompany("Company " + id);
        posting.setDescription("Description " + id);
        posting.setLocation("Montreal");
        posting.setCategory("Software");
        posting.setDateCreated(LocalDateTime.now().minusDays(id));
        posting.setDeadline(deadline);
        posting.setArchived(archived);
        return posting;
    }

    private static JobPosting open(int id, String title) {
        return posting(id, title, LocalDateTime.now().plusDays(30), false);
    }

    private static List<Integer> sentIds(JobMatchRequest request) {
        return request.jobs().stream().map(job -> job.id()).toList();
    }

    @Test
    void sendsOnlyOpenPostingsTheUserHasNotAppliedTo() {
        var service = service();
        when(postings.findAll()).thenReturn(List.of(
                open(1, "Backend Developer"),
                posting(2, "Archived role", LocalDateTime.now().plusDays(30), true),
                posting(3, "Expired role", LocalDateTime.now().minusDays(1), false),
                posting(4, "No deadline role", null, false),
                open(5, "Applied role"),
                open(6, "Saved role")));
        JobApplication applied = new JobApplication();
        applied.setJobPostingId(5);
        applied.setUserId(USER);
        when(applications.findAllByUserIdOrderByAppliedAtDescIdDesc(USER)).thenReturn(List.of(applied));
        SavedJob saved = new SavedJob();
        saved.setJobPostingId(6);
        saved.setUserId(USER);
        when(savedJobs.findAllByUserIdOrderBySavedAtDescIdDesc(USER)).thenReturn(List.of(saved));

        var result = service.findMatches(USER, 7);

        assertEquals(List.of(1, 4, 6), sentIds(sent.get()));
        assertEquals(List.of("Applied role", "Saved role"), sent.get().interests());
        assertEquals(RESUME, sent.get().resume());
        assertEquals(3, result.jobsConsidered());
        assertEquals("resume.docx", result.resumeFileName());
    }

    @Test
    void keepsOnlyPostingsThatWereSentAndOrdersThemByScore() {
        var service = service();
        when(postings.findAll()).thenReturn(List.of(
                open(1, "Backend Developer"), open(2, "Data Analyst"), open(3, "QA Tester"),
                posting(9, "Archived role", null, true)));
        reply = List.of(
                new RankedJob(2, 60, List.of("You list SQL, which the posting asks for.")),
                new RankedJob(99, 95, List.of("Made-up posting.")),
                new RankedJob(9, 90, List.of("Archived posting that was never sent.")),
                new RankedJob(1, 150, List.of("You build Spring Boot APIs.", " ", "You use Java.")),
                new RankedJob(2, 10, List.of("Duplicate of posting 2.")),
                new RankedJob(3, 40, List.of()));

        var matches = service.findMatches(USER, 7).matches();

        assertEquals(2, matches.size());
        assertEquals(1, matches.get(0).job().getId());
        assertEquals(100, matches.get(0).score());
        assertEquals(List.of("You build Spring Boot APIs.", "You use Java."), matches.get(0).reasons());
        assertEquals(2, matches.get(1).job().getId());
        assertEquals(60, matches.get(1).score());
    }

    @Test
    void returnsAtMostFiveMatchesWithScoresBetweenZeroAndOneHundred() {
        var service = service();
        List<JobPosting> all = new ArrayList<>();
        List<RankedJob> ranked = new ArrayList<>();
        for (int id = 1; id <= 8; id++) {
            all.add(open(id, "Role " + id));
            ranked.add(new RankedJob(id, id == 8 ? -20 : id * 10, List.of("Reason " + id)));
        }
        when(postings.findAll()).thenReturn(all);
        reply = ranked;

        var matches = service.findMatches(USER, 7).matches();

        assertEquals(5, matches.size());
        assertEquals(List.of(7, 6, 5, 4, 3), matches.stream().map(match -> match.job().getId()).toList());
        assertTrue(matches.stream().allMatch(match -> match.score() >= 0 && match.score() <= 100));
    }

    @Test
    void doesNotCallTheAiServiceWhenNoPostingsAreOpen() {
        var service = service();
        when(postings.findAll()).thenReturn(List.of(posting(1, "Expired", LocalDateTime.now().minusDays(2), false)));

        var result = service.findMatches(USER, 7);

        assertNull(sent.get());
        assertEquals(0, result.jobsConsidered());
        assertTrue(result.matches().isEmpty());
    }

    @Test
    void sendsTheNewestFortyPostingsWithShortDescriptions() {
        var service = service();
        List<JobPosting> all = new ArrayList<>();
        for (int id = 1; id <= 45; id++) {
            JobPosting posting = open(id, "Role " + id);
            posting.setDescription("x".repeat(2000));
            all.add(posting);
        }
        when(postings.findAll()).thenReturn(all);

        service.findMatches(USER, 7);

        assertEquals(40, sent.get().jobs().size());
        assertEquals(1, sent.get().jobs().get(0).id());
        assertTrue(sent.get().jobs().stream().allMatch(job -> job.description().length() <= 600));
    }

    @Test
    void anEmptyReplyMeansNoMatches() {
        var service = service();
        when(postings.findAll()).thenReturn(List.of(open(1, "Backend Developer")));

        var result = service.findMatches(USER, 7);

        assertEquals(1, result.jobsConsidered());
        assertTrue(result.matches().isEmpty());
    }

    private static ResumeResponseModel saved(int id, String fileName, LocalDateTime uploadedAt) {
        return new ResumeResponseModel(id, USER, fileName, "application/octet-stream", 1000L, uploadedAt);
    }

    @Test
    void usesTheNewestPdfOrDocxResumeWhenNoneIsChosen() {
        var service = service();
        LocalDateTime now = LocalDateTime.now();
        when(savedResumes.getResumesForUser(USER)).thenReturn(List.of(
                saved(3, "notes.txt", now.minusDays(1)),
                saved(2, "cv-new.DOCX", now.minusDays(2)),
                saved(1, "cv-old.pdf", now.minusDays(9))));
        when(postings.findAll()).thenReturn(List.of(open(1, "Backend Developer")));

        service.findMatches(USER, null);

        assertEquals(List.of(2), loadedResumeIds);
    }

    @Test
    void usesTheChosenResumeWhenOneIsGiven() {
        var service = service();
        when(postings.findAll()).thenReturn(List.of(open(1, "Backend Developer")));

        service.findMatches(USER, 7);

        assertEquals(List.of(7), loadedResumeIds);
    }

    @Test
    void withoutASavedResumeAsksForOneAndSendsNothing() {
        var service = service();
        when(savedResumes.getResumesForUser(USER)).thenReturn(List.of(saved(3, "notes.txt", LocalDateTime.now())));

        var error = assertThrows(ResponseStatusException.class, () -> service.findMatches(USER, null));

        assertEquals(404, error.getStatusCode().value());
        assertTrue(loadedResumeIds.isEmpty());
        assertNull(sent.get());
    }

    @Test
    void aResumeThatIsNotTheUsersStopsBeforeAnythingIsSent() {
        var service = service();

        var error = assertThrows(ResponseStatusException.class, () -> service.findMatches(USER, 404));

        assertEquals(404, error.getStatusCode().value());
        assertNull(sent.get());
    }
}
