package com.example.careercontactapi.JobMatchingManagement.presentationlayer;

import com.example.careercontactapi.JobMatchingManagement.businesslayer.JobMatchService;
import com.example.careercontactapi.UserManagement.businesslayer.UserService;
import com.example.careercontactapi.UserManagement.datalayer.UserRole;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Task 16.1: job postings matched to the job seeker's CV by AI. Uses the
 * resumeId parameter when given, otherwise the user's default (newest) CV.
 */
@RestController
@RequestMapping("/api/v1/job-postings")
@CrossOrigin(origins = "http://localhost:3000", allowCredentials = "true")
public class JobMatchController {

    private final JobMatchService jobMatchService;
    private final UserService userService;

    public JobMatchController(JobMatchService jobMatchService, UserService userService) {
        this.jobMatchService = jobMatchService;
        this.userService = userService;
    }

    @GetMapping("/matches")
    public ResponseEntity<JobMatchResponseModel> findMatches(
            @RequestParam(required = false) Integer resumeId,
            @AuthenticationPrincipal OidcUser principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        userService.requireRole(principal.getSubject(), UserRole.JOB_SEEKER);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(jobMatchService.findMatches(principal.getSubject(), resumeId));
    }
}
