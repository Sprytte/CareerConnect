package com.example.careercontactapi.JobMatchingManagement.businesslayer;

import java.util.List;

/** Ranks open job postings against a resume. Implemented by the AI provider. */
public interface JobMatchGenerator {

    List<RankedJob> rank(JobMatchRequest request);
}
