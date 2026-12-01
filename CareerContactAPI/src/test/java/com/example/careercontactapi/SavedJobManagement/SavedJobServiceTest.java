package com.example.careercontactapi.SavedJobManagement;

import com.example.careercontactapi.JobPostingManagement.datalayer.JobPosting;
import com.example.careercontactapi.JobPostingManagement.datalayer.JobPostingRepository;
import com.example.careercontactapi.SavedJobManagement.businesslayer.SavedJobService;
import com.example.careercontactapi.SavedJobManagement.datalayer.SavedJob;
import com.example.careercontactapi.SavedJobManagement.datalayer.SavedJobRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Task 9.3: the service lists, saves and removes saved jobs for the signed-in user only. */
class SavedJobServiceTest {
    private final SavedJobRepository savedJobs = mock(SavedJobRepository.class);
    private final JobPostingRepository postings = mock(JobPostingRepository.class);
    private final SavedJobService service = new SavedJobService(savedJobs, postings);

    private static final LocalDateTime SAVED_AT = LocalDateTime.of(2026, 11, 9, 18, 0);

    private SavedJob saved(int id, int jobId) {
        return SavedJob.builder().id(id).userId("user|one").jobPostingId(jobId).savedAt(SAVED_AT).build();
    }

    private JobPosting posting(int id) {
        return JobPosting.builder().id(id).userId("recruiter|one").jobName("Developer").company("Fixture employer")
                .location("Montreal").deadline(LocalDateTime.now().plusDays(30)).build();
    }

    private int statusOf(Runnable call) {
        return assertThrows(ResponseStatusException.class, call::run).getStatusCode().value();
    }

    @Test
    void listsOnlyTheAuthenticatedUsersSavedJobsWithPostingDetails() {
        when(savedJobs.findAllByUserIdOrderBySavedAtDescIdDesc("user|one")).thenReturn(List.of(saved(1, 20)));
        when(postings.findAllById(anyList())).thenReturn(List.of(posting(20)));

        var result = service.getSavedJobs("user|one");

        assertEquals(1, result.size());
        assertEquals(20, result.get(0).jobId());
        assertEquals(SAVED_AT, result.get(0).savedAt());
        assertEquals("Developer", result.get(0).job().getJobName());
        assertEquals("Fixture employer", result.get(0).job().getCompany());
        verify(savedJobs).findAllByUserIdOrderBySavedAtDescIdDesc("user|one");
        verify(postings).findAllById(List.of(20));
    }

    @Test
    void aDeletedPostingStaysInTheListWithoutDetails() {
        when(savedJobs.findAllByUserIdOrderBySavedAtDescIdDesc("user|one")).thenReturn(List.of(saved(1, 20)));
        when(postings.findAllById(anyList())).thenReturn(List.of());

        var result = service.getSavedJobs("user|one");

        assertEquals(20, result.get(0).jobId());
        assertNull(result.get(0).job());
    }

    @Test
    void anAccountWithNothingSavedGetsAnEmptyList() {
        when(savedJobs.findAllByUserIdOrderBySavedAtDescIdDesc("user|one")).thenReturn(List.of());
        when(postings.findAllById(anyList())).thenReturn(List.of());

        assertTrue(service.getSavedJobs("user|one").isEmpty());
    }

    @Test
    void savingStoresTheJobForTheAuthenticatedUser() {
        when(postings.findById(20)).thenReturn(Optional.of(posting(20)));
        when(savedJobs.findByUserIdAndJobPostingId("user|one", 20)).thenReturn(Optional.empty());
        when(savedJobs.save(any(SavedJob.class))).thenReturn(saved(1, 20));

        var result = service.saveJob("user|one", 20);

        assertEquals(20, result.jobId());
        assertEquals("Developer", result.job().getJobName());
        verify(savedJobs).save(any(SavedJob.class));
    }

    @Test
    void savingTwiceKeepsTheOriginalEntry() {
        when(postings.findById(20)).thenReturn(Optional.of(posting(20)));
        when(savedJobs.findByUserIdAndJobPostingId("user|one", 20)).thenReturn(Optional.of(saved(1, 20)));

        var result = service.saveJob("user|one", 20);

        assertEquals(SAVED_AT, result.savedAt());
        verify(savedJobs, never()).save(any(SavedJob.class));
    }

    @Test
    void anArchivedPostingCannotBeSaved() {
        JobPosting archived = posting(20);
        archived.setArchived(true);
        when(postings.findById(20)).thenReturn(Optional.of(archived));

        assertEquals(400, statusOf(() -> service.saveJob("user|one", 20)));
        verify(savedJobs, never()).save(any(SavedJob.class));
    }

    @Test
    void anArchivedPostingStaysInTheListAndIsMarkedArchived() {
        JobPosting archived = posting(20);
        archived.setArchived(true);
        when(savedJobs.findAllByUserIdOrderBySavedAtDescIdDesc("user|one")).thenReturn(List.of(saved(1, 20)));
        when(postings.findAllById(anyList())).thenReturn(List.of(archived));

        var result = service.getSavedJobs("user|one");

        assertEquals(20, result.get(0).jobId());
        assertTrue(result.get(0).job().isArchived());
    }

    @Test
    void anOpenPostingIsNotMarkedArchived() {
        when(postings.findById(20)).thenReturn(Optional.of(posting(20)));
        when(savedJobs.findByUserIdAndJobPostingId("user|one", 20)).thenReturn(Optional.of(saved(1, 20)));

        assertFalse(service.saveJob("user|one", 20).job().isArchived());
    }

    @Test
    void marksWhetherEachSavedPostingStillAcceptsApplications() {
        JobPosting open = posting(20);
        JobPosting pastDeadline = posting(21);
        pastDeadline.setDeadline(LocalDateTime.now().minusDays(1));
        JobPosting archived = posting(22);
        archived.setArchived(true);
        JobPosting noDeadline = posting(23);
        noDeadline.setDeadline(null);
        when(savedJobs.findAllByUserIdOrderBySavedAtDescIdDesc("user|one"))
                .thenReturn(List.of(saved(1, 20), saved(2, 21), saved(3, 22), saved(4, 23), saved(5, 24)));
        when(postings.findAllById(anyList())).thenReturn(List.of(open, pastDeadline, archived, noDeadline));

        var result = service.getSavedJobs("user|one");

        assertTrue(result.get(0).open());
        assertFalse(result.get(1).open());
        assertFalse(result.get(2).open());
        assertTrue(result.get(3).open());
        assertFalse(result.get(4).open()); // posting deleted
    }

    @Test
    void savingAJobThatDoesNotExistIsNotFound() {
        when(postings.findById(99)).thenReturn(Optional.empty());

        assertEquals(404, statusOf(() -> service.saveJob("user|one", 99)));
        verify(savedJobs, never()).save(any(SavedJob.class));
    }

    @Test
    void removingDeletesOnlyTheAuthenticatedUsersEntry() {
        when(savedJobs.findByUserIdAndJobPostingId("user|one", 20)).thenReturn(Optional.of(saved(1, 20)));

        service.removeSavedJob("user|one", 20);

        verify(savedJobs).findByUserIdAndJobPostingId("user|one", 20);
        verify(savedJobs).delete(any(SavedJob.class));
    }

    @Test
    void removingAJobThatIsNotSavedSucceedsWithoutDeleting() {
        when(savedJobs.findByUserIdAndJobPostingId("user|one", 20)).thenReturn(Optional.empty());

        service.removeSavedJob("user|one", 20);

        verify(savedJobs, never()).delete(any(SavedJob.class));
    }

    @Test
    void absentIdentityCannotReachTheRepositories() {
        assertEquals(401, statusOf(() -> service.getSavedJobs(null)));
        assertEquals(401, statusOf(() -> service.saveJob(" ", 20)));
        assertEquals(401, statusOf(() -> service.removeSavedJob(null, 20)));
        verifyNoInteractions(savedJobs, postings);
    }

    @Test
    void aMissingJobIdIsRejected() {
        assertEquals(400, statusOf(() -> service.saveJob("user|one", null)));
        assertEquals(400, statusOf(() -> service.removeSavedJob("user|one", null)));
        verifyNoInteractions(savedJobs, postings);
    }
    @Test
void retrievesAnIndividualSavedJob() {
    when(savedJobs.findByUserIdAndJobPostingId("user|one", 20))
            .thenReturn(Optional.of(saved(1, 20)));
    when(postings.findById(20))
            .thenReturn(Optional.of(posting(20)));

    var result = service.getSavedJob("user|one", 20);

    assertEquals(20, result.jobId());
    assertEquals(SAVED_AT, result.savedAt());
    assertEquals("Developer", result.job().getJobName());
    assertTrue(result.open());
}

@Test
void anUnsavedJobReturnsNotFound() {
    when(savedJobs.findByUserIdAndJobPostingId("user|one", 20))
            .thenReturn(Optional.empty());

    assertEquals(404, statusOf(
            () -> service.getSavedJob("user|one", 20)));

    verifyNoInteractions(postings);
}

@Test
void cannotRetrieveAnotherUsersSavedJob() {
    when(savedJobs.findByUserIdAndJobPostingId("user|two", 20))
            .thenReturn(Optional.empty());

    assertEquals(404, statusOf(
            () -> service.getSavedJob("user|two", 20)));

    verify(savedJobs).findByUserIdAndJobPostingId("user|two", 20);
    verifyNoInteractions(postings);
}

@Test
void retrievesSavedJobEvenWhenPostingWasDeleted() {
    when(savedJobs.findByUserIdAndJobPostingId("user|one", 20))
            .thenReturn(Optional.of(saved(1, 20)));
    when(postings.findById(20))
            .thenReturn(Optional.empty());

    var result = service.getSavedJob("user|one", 20);

    assertEquals(20, result.jobId());
    assertNull(result.job());
    assertFalse(result.open());
}

@Test
void rejectsInvalidJobIdsForRetrievalAndRemoval() {
    for (Integer id : new Integer[]{null, 0, -1}) {
        assertEquals(400, statusOf(
                () -> service.getSavedJob("user|one", id)));
        assertEquals(400, statusOf(
                () -> service.removeSavedJob("user|one", id)));
    }

    verifyNoInteractions(savedJobs, postings);
}

@Test
void individualRetrievalRequiresAuthentication() {
    assertEquals(401, statusOf(
            () -> service.getSavedJob(null, 20)));

    verifyNoInteractions(savedJobs, postings);
}
}
