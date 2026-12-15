package com.codeforge.backend.assignment.dto;

public record AssignmentProblemResponse(long id, long problemId, String title, int orderIndex, int points) {}
