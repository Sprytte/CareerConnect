package com.example.careercontactapi.JobMatchingManagement.presentationlayer;

import com.example.careercontactapi.JobPostingManagement.presentationlayer.JobPostingResponseModel;

import java.util.List;

/** One recommended posting with its match score (0 to 100) and the reasons for it. */
public record JobMatchItemModel(
        JobPostingResponseModel job,
        int score,
        List<String> reasons
) {
}
