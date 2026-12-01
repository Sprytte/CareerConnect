package com.example.careercontactapi.SavedJobManagement;

import com.example.careercontactapi.SavedJobManagement.businesslayer.SavedJobService;
import com.example.careercontactapi.SavedJobManagement.presentationlayer.SavedJobController;
import com.example.careercontactapi.UserManagement.businesslayer.UserService;
import com.example.careercontactapi.UserManagement.datalayer.UserRole;
import com.example.careercontactapi.UserManagement.presentationlayer.UserRequestModel;
import com.example.careercontactapi.UserManagement.presentationlayer.UserResponseModel;
import com.example.careercontactapi.UserManagement.presentationlayer.UserUpdateRequestModel;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.server.ResponseStatusException;
import com.example.careercontactapi.SavedJobManagement.presentationlayer.SavedJobRequestModel;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Task 9.3: the controller requires a signed-in job seeker and takes the account from the session. */
class SavedJobControllerTest {

    private int statusOf(Runnable call) {
        return assertThrows(ResponseStatusException.class, call::run).getStatusCode().value();
    }

    /** Records role checks and refuses every account except "user|one", like a recruiter would be. */
    private static final class FakeUserService implements UserService {
        final List<String> checked = new ArrayList<>();

        @Override
        public void requireRole(String userId, UserRole role) {
            checked.add(userId + ":" + role);
            if (!"user|one".equals(userId) || role != UserRole.JOB_SEEKER) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This feature is for job seekers");
            }
        }

        @Override public UserResponseModel addUser(UserRequestModel request) { throw new UnsupportedOperationException(); }
        @Override public UserResponseModel getUser(String userId) { throw new UnsupportedOperationException(); }
        @Override public UserResponseModel updateUser(String userId, UserUpdateRequestModel request) { throw new UnsupportedOperationException(); }
        @Override public UserResponseModel setRole(String userId, UserRole role) { throw new UnsupportedOperationException(); }
        @Override public boolean userExists(String userId) { throw new UnsupportedOperationException(); }
    }

    @Test
    void refusesAccountsThatAreNotJobSeekers() {
        var backend = mock(SavedJobService.class);
        var users = new FakeUserService();
        var controller = new SavedJobController(backend, users);
        var recruiter = mock(OidcUser.class);
        when(recruiter.getSubject()).thenReturn("recruiter|one");

        assertEquals(403, statusOf(() -> controller.getSavedJobs(recruiter)));
        assertEquals(403, statusOf(() -> controller.saveJob(20, recruiter)));
        assertEquals(403, statusOf(() -> controller.removeSavedJob(20, recruiter)));
        assertEquals(3, users.checked.size());
        verifyNoInteractions(backend);
    }

    @Test
    void requiresASessionAndDerivesIdentityFromThePrincipal() {
        var backend = mock(SavedJobService.class);
        var users = new FakeUserService();
        var controller = new SavedJobController(backend, users);

        assertEquals(401, controller.getSavedJobs(null).getStatusCode().value());
        assertEquals(401, controller.saveJob(20, null).getStatusCode().value());
        assertEquals(401, controller.removeSavedJob(20, null).getStatusCode().value());
        verifyNoInteractions(backend);

        var principal = mock(OidcUser.class);
        when(principal.getSubject()).thenReturn("user|one");
        when(backend.getSavedJobs("user|one")).thenReturn(List.of());

        var list = controller.getSavedJobs(principal);
        assertEquals(200, list.getStatusCode().value());
        assertEquals("no-store", list.getHeaders().getCacheControl());
        assertEquals(200, controller.saveJob(20, principal).getStatusCode().value());
        assertEquals(204, controller.removeSavedJob(20, principal).getStatusCode().value());
        verify(backend).getSavedJobs("user|one");
        verify(backend).saveJob("user|one", 20);
        verify(backend).removeSavedJob("user|one", 20);
        assertEquals(List.of("user|one:JOB_SEEKER", "user|one:JOB_SEEKER", "user|one:JOB_SEEKER"), users.checked);
    }
    @Test
void savesJobFromRequestBody() {
    var backend = mock(SavedJobService.class);
    var users = new FakeUserService();
    var controller = new SavedJobController(backend, users);
    var principal = mock(OidcUser.class);

    when(principal.getSubject()).thenReturn("user|one");

    var request = new SavedJobRequestModel(20);

    assertEquals(200,
            controller.saveJob(request, principal)
                    .getStatusCode().value());

    verify(backend).saveJob("user|one", 20);
}

@Test
void rejectsInvalidJobIds() {
    var backend = mock(SavedJobService.class);
    var controller = new SavedJobController(
            backend, new FakeUserService());
    var principal = mock(OidcUser.class);
when(principal.getSubject()).thenReturn("user|one");
    assertEquals(400, statusOf(() ->
            controller.saveJob(
                    new SavedJobRequestModel(null), principal)));

    assertEquals(400, statusOf(() ->
            controller.saveJob(
                    new SavedJobRequestModel(-1), principal)));

    assertEquals(400, statusOf(() ->
            controller.saveJob(
                    new SavedJobRequestModel(0), principal)));

    verifyNoInteractions(backend);
}

@Test
void rejectsUnauthenticatedSaveRequest() {
    var backend = mock(SavedJobService.class);
    var controller = new SavedJobController(
            backend, new FakeUserService());

    assertEquals(401,
            controller.saveJob(
                    new SavedJobRequestModel(20), null)
                    .getStatusCode().value());

    verifyNoInteractions(backend);
}

@Test
void rejectsRecruiterSaveRequest() {
    var backend = mock(SavedJobService.class);
    var controller = new SavedJobController(
            backend, new FakeUserService());
    var recruiter = mock(OidcUser.class);

    when(recruiter.getSubject()).thenReturn("recruiter|one");

    assertEquals(403, statusOf(() ->
            controller.saveJob(
                    new SavedJobRequestModel(20), recruiter)));

    verifyNoInteractions(backend);
}

    @Test
void retrievesSavedJobForAuthenticatedJobSeeker() {
    var backend = mock(SavedJobService.class);
    var users = new FakeUserService();
    var controller = new SavedJobController(backend, users);
    var principal = mock(OidcUser.class);

    when(principal.getSubject()).thenReturn("user|one");

    var response = controller.getSavedJob(20, principal);

    assertEquals(200, response.getStatusCode().value());
    assertEquals("no-store", response.getHeaders().getCacheControl());

    verify(backend).getSavedJob("user|one", 20);
    assertEquals(List.of("user|one:JOB_SEEKER"), users.checked);
}

@Test
void individualRetrievalRejectsUnauthenticatedUsers() {
    var backend = mock(SavedJobService.class);
    var controller = new SavedJobController(
            backend, new FakeUserService());

    assertEquals(401,
            controller.getSavedJob(20, null).getStatusCode().value());

    verifyNoInteractions(backend);
}

@Test
void individualRetrievalRejectsRecruiters() {
    var backend = mock(SavedJobService.class);
    var controller = new SavedJobController(
            backend, new FakeUserService());
    var recruiter = mock(OidcUser.class);

    when(recruiter.getSubject()).thenReturn("recruiter|one");

    assertEquals(403, statusOf(
            () -> controller.getSavedJob(20, recruiter)));

    verifyNoInteractions(backend);
}
}
