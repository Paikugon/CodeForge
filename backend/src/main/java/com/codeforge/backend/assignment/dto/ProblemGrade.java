package com.codeforge.backend.assignment.dto;

import com.codeforge.backend.assignment.enums.ProgressStatus;

public record ProblemGrade(long assignmentProblemId, long problemId, String title, int maxPoints,
                           int points, ProgressStatus status, long submissions, long usedAttempts,
                           long pending, long systemErrors, long accepted, long lateSubmissions, boolean acceptedLate) {}
