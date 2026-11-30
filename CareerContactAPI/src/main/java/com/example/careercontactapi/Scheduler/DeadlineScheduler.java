package com.example.careercontactapi.Scheduler;

import com.example.careercontactapi.JobApplicationManagement.datalayer.JobApplication;
import com.example.careercontactapi.JobApplicationManagement.datalayer.JobApplicationRepository;
import com.example.careercontactapi.JobApplicationManagement.datalayer.JobApplicationStatus;
import com.example.careercontactapi.JobPostingManagement.datalayer.JobPosting;
import com.example.careercontactapi.JobPostingManagement.datalayer.JobPostingRepository;
import com.example.careercontactapi.MailManagement.EmailService;
import com.example.careercontactapi.SavedJobManagement.datalayer.SavedJob;
import com.example.careercontactapi.SavedJobManagement.datalayer.SavedJobRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Component
@RequiredArgsConstructor
public class DeadlineScheduler {
    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final SavedJobRepository savedJobRepository;
    private final EmailService emailService;

    // Checks every 5 minutes
    @Scheduled(cron = "0 */5 * * * *")
    public void checkIfDeadlinePassed() {
        LocalDateTime now = LocalDateTime.now();

        // Archive job postings whose deadline has passed
        List<JobPosting> oldJobPostings = jobPostingRepository.findAll();
        oldJobPostings.stream().filter(j -> !j.isArchived()).forEach(j -> {
            if (j.getDeadline().isBefore(now)) {
                j.setArchived(true);
                jobPostingRepository.save(j);

                // Mark the applications as "under review"
                jobApplicationRepository.findAllByJobPostingId(j.getId()).forEach(application -> {
                    application.setStatus(JobApplicationStatus.UNDER_REVIEW.value());
                    emailService.sendUpdatedJobApplicationAlert(application);
                    jobApplicationRepository.save(application);
                });
            }
        });

        // Alert jobseekers when one of their saved jobs is nearing the deadline
        List<SavedJob> savedJobs = savedJobRepository.findAll();
        savedJobs.forEach(savedJob -> {
            JobPosting j = jobPostingRepository.findById(savedJob.getJobPostingId())
                    .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Notification not found"
                ));
            if (!j.isArchived() && !j.isDeadlineAlerted()) {
                if (now.until(j.getDeadline(), ChronoUnit.HOURS) <= 24) {
                    jobApplicationRepository.findAllByJobPostingId(j.getId())
                            .forEach(emailService::sendUpcomingDeadlineReminder);
                    j.setDeadlineAlerted(true);
                    jobPostingRepository.save(j);
                }
            }
        });

        // Alert recruiters and jobseekers of upcoming interviews
        List<JobApplication> jobApplications = jobApplicationRepository.findAll();
        jobApplications.stream().filter(j ->
                j.getStatus().equals("Interview") &&
                j.getInterviewTimeSlot() != null &&
                !j.isInterviewAlerted() &&
                !jobPostingRepository.findById(j.getJobPostingId()).orElseThrow().isArchived())
                .forEach(j -> {
                    if (now.until(j.getInterviewTimeSlot(), ChronoUnit.HOURS) <= 24) {
                        j.setInterviewAlerted(true);
                        emailService.sendUpcomingInterviewReminder(
                                j, jobPostingRepository.findById(j.getJobPostingId()).get()
                        );
                    }
        });
    }
}
