package com.example.careercontactapi.JobMatchingManagement.businesslayer;

/** An open job posting as sent to the AI service. */
public record JobMatchCandidate(
        int id,
        String title,
        String company,
        String location,
        String category,
        String description
) {
}
