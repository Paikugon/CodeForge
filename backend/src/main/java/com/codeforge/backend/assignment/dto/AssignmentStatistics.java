package com.codeforge.backend.assignment.dto;

import java.math.BigDecimal;
import java.util.List;

public record AssignmentStatistics(long assignmentId, long students, long completed, long notSubmitted,
                                   long submissions, long maxPoints, BigDecimal averagePoints,
                                   List<ProblemStatistics> problems) {
    public record ProblemStatistics(long problemId, String title, int maxPoints, long solved,
                                    long notSubmitted, long submissions, long lateSubmissions,
                                    long pending, long systemErrors, long judged, long accepted,
                                    BigDecimal acceptanceRate) {}
}
