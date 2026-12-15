package com.codeforge.backend.assignment.dto;

import com.codeforge.backend.assignment.enums.AssignmentAudience;
import com.codeforge.backend.submission.enums.SubmissionLanguage;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

public record AssignmentRequest(
        @NotBlank @Size(max = 255) String title,
        @Size(max = 100000) String description,
        AssignmentAudience audience,
        Set<@NotNull @Positive Long> recipientIds,
        OffsetDateTime opensAt, OffsetDateTime dueAt, OffsetDateTime closesAt,
        Boolean allowLate, @Positive Integer maxAttempts,
        Set<@NotNull SubmissionLanguage> languages,
        List<@NotNull @Valid AssignmentProblemRequest> problems) {

    public AssignmentRequest {
        allowLate = Boolean.TRUE.equals(allowLate);
        if (audience == null) audience = AssignmentAudience.ALL_MEMBERS;
        if (recipientIds == null) recipientIds = Set.of();
        if (languages == null) languages = Set.of();
        if (problems == null) problems = List.of();
    }
}
