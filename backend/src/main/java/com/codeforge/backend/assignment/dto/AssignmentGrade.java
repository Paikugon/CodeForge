package com.codeforge.backend.assignment.dto;

import java.util.List;

public record AssignmentGrade(long assignmentId, long userId, String username, long points, long maxPoints,
                              int solved, int problemCount, long submissions, boolean completed,
                              List<ProblemGrade> problems, Integer rank) {
    public AssignmentGrade withRank(int rank) {
        return new AssignmentGrade(assignmentId, userId, username, points, maxPoints, solved,
                problemCount, submissions, completed, problems, rank);
    }
}
