package com.codeforge.backend.assignment.dto;

import jakarta.validation.constraints.Positive;

public record AssignmentProblemRequest(@Positive long problemId, @Positive int points) {}
