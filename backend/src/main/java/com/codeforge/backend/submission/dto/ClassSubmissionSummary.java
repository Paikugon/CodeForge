package com.codeforge.backend.submission.dto;

import com.codeforge.backend.submission.enums.SubmissionStatus;
import com.codeforge.backend.submission.enums.SubmissionVerdict;
import java.time.OffsetDateTime;

public record ClassSubmissionSummary(long id, long assignmentId, long assignmentProblemId,
        long problemId, long userId, String username, String language, SubmissionStatus status,
        SubmissionVerdict verdict, Integer executionTimeMs, Integer memoryUsedKb,
        boolean late, int attemptNumber, OffsetDateTime createdAt) {}
