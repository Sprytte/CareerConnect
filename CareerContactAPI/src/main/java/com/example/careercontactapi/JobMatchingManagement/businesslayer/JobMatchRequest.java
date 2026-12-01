package com.example.careercontactapi.JobMatchingManagement.businesslayer;

import com.example.careercontactapi.ResumeFeedbackManagement.businesslayer.ResumeDocument;

import java.util.List;

/** Everything the AI service sees: the resume, the user's job interests and the open postings. */
public record JobMatchRequest(
        ResumeDocument resume,
        List<String> interests,
        List<JobMatchCandidate> jobs
) {
}
