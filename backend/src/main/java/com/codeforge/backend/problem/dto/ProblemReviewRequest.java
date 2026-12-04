package com.codeforge.backend.problem.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProblemReviewRequest(
        @NotBlank @Size(max = 2000) String reviewNote) {

    public ProblemReviewRequest {
        if (reviewNote != null) {
            reviewNote = reviewNote.strip();
        }
    }
}