package com.codeforge.backend.assignment.dto;

import java.util.List;

public record ClassroomGrade(long userId, String username, long points, long maxPoints, int completed,
                             int assigned, long submissions, List<AssignmentScore> assignments) {
    public record AssignmentScore(long assignmentId, String title, long points, long maxPoints,
                                  boolean completed, long submissions) {}
}
