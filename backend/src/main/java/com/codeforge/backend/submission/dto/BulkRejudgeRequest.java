package com.codeforge.backend.submission.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.Set;

public record BulkRejudgeRequest(
        @Positive Long problemId,
        @Positive Long assignmentId,
        @Size(min = 1, max = 100) Set<@NotNull @Positive Long> ids) {}
