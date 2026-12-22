package com.codeforge.backend.assignment.dto;

import java.util.List;

public record AssignmentGrade(long assignmentId, long userId, String username, long points, long maxPoints,
                              int solved, int problemCount, long submissions, boolean completed,
                              List<ProblemGrade> problems) {}
