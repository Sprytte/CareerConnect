package com.example.careercontactapi.JobMatchingManagement.presentationlayer;

import java.util.List;

/**
 * AI job matches for one of the user's saved resumes. jobsConsidered is the
 * number of open postings sent to the AI service.
 */
public record JobMatchResponseModel(
        String resumeFileName,
        int jobsConsidered,
        List<JobMatchItemModel> matches
) {
}
