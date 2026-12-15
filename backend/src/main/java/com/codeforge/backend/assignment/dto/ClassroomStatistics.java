package com.codeforge.backend.assignment.dto;

import java.math.BigDecimal;

public record ClassroomStatistics(long classroomId, long students, long assignments,
                                  long assigned, long completed, long notSubmitted,
                                  long submissions, BigDecimal completionRate) {}
