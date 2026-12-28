package com.codeforge.backend.assignment.dto;

import com.codeforge.backend.assignment.enums.AssignmentAudience;
import com.codeforge.backend.assignment.enums.AssignmentStatus;
import com.codeforge.backend.submission.enums.SubmissionLanguage;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AssignmentResponse(long id, long classroomId, long createdBy, String title,
        AssignmentStatus status, OffsetDateTime opensAt, OffsetDateTime dueAt, OffsetDateTime closesAt,
        boolean allowLate, Integer maxAttempts, Set<SubmissionLanguage> languages,
        AssignmentAudience audience, Set<Long> recipientIds, String description,
        List<AssignmentProblemResponse> problems, Long totalPoints, OffsetDateTime serverTime) {}
