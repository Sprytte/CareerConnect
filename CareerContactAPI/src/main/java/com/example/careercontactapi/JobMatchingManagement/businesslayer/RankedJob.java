package com.example.careercontactapi.JobMatchingManagement.businesslayer;

import java.util.List;

/** One posting ranked by the AI service, before it is checked against the postings that were sent. */
public record RankedJob(int jobId, int score, List<String> reasons) {
}
