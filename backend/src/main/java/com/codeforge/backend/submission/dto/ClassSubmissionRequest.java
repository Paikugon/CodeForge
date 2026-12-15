package com.codeforge.backend.submission.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ClassSubmissionRequest(@NotBlank String language, @NotBlank @Size(max = 100000) String sourceCode) {}
