package com.example.careercontactapi.JobMatchingManagement;

import com.example.careercontactapi.JobMatchingManagement.businesslayer.JobMatchService;
import com.example.careercontactapi.JobMatchingManagement.presentationlayer.JobMatchController;
import com.example.careercontactapi.JobMatchingManagement.presentationlayer.JobMatchResponseModel;
import com.example.careercontactapi.UserManagement.businesslayer.UserService;
import com.example.careercontactapi.UserManagement.datalayer.UserRole;
import com.example.careercontactapi.UserManagement.presentationlayer.UserRequestModel;
import com.example.careercontactapi.UserManagement.presentationlayer.UserResponseModel;
import com.example.careercontactapi.UserManagement.presentationlayer.UserUpdateRequestModel;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Task 16.1: job matches are for signed-in job seekers, using the account from the session. */
class JobMatchControllerTest {

    /** Refuses every account except "user|one", like a recruiter would be. */
    private static final class FakeUserService implements UserService {
        @Override
        public void requireRole(String userId, UserRole role) {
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

    private final List<String> calls = new ArrayList<>();
    private final JobMatchResponseModel result = new JobMatchResponseModel("resume.pdf", 3, List.of());
    private final JobMatchService service = new JobMatchService(null, null, null, null, null, null) {
        @Override
        public JobMatchResponseModel findMatches(String userId, Integer resumeId) {
            calls.add(userId + " " + resumeId);
            return result;
        }
    };
    private final JobMatchController controller = new JobMatchController(service, new FakeUserService());

    @Test
    void requiresASignedInUser() {
        assertEquals(401, controller.findMatches(7, null).getStatusCode().value());
        assertTrue(calls.isEmpty());
    }

    @Test
    void refusesAccountsThatAreNotJobSeekers() {
        var recruiter = mock(OidcUser.class);
        when(recruiter.getSubject()).thenReturn("recruiter|one");

        var error = assertThrows(ResponseStatusException.class, () -> controller.findMatches(7, recruiter));

        assertEquals(403, error.getStatusCode().value());
        assertTrue(calls.isEmpty());
    }

    @Test
    void returnsTheMatchesForTheSignedInJobSeekerWithoutCaching() {
        var seeker = mock(OidcUser.class);
        when(seeker.getSubject()).thenReturn("user|one");

        var response = controller.findMatches(7, seeker);

        assertEquals(200, response.getStatusCode().value());
        assertEquals("no-store", response.getHeaders().getCacheControl());
        assertEquals(result, response.getBody());
        assertEquals(List.of("user|one 7"), calls);
    }

    @Test
    void passesNoResumeIdSoTheDefaultCvIsUsed() {
        var seeker = mock(OidcUser.class);
        when(seeker.getSubject()).thenReturn("user|one");

        assertEquals(200, controller.findMatches(null, seeker).getStatusCode().value());
        assertEquals(List.of("user|one null"), calls);
    }
}
