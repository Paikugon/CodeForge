package com.codeforge.backend.problem.dto;

import com.codeforge.backend.problem.enums.ProblemDifficulty;
import com.codeforge.backend.problem.enums.ProblemVisibility;
import com.codeforge.backend.problem.enums.ProblemStatus;
import com.codeforge.backend.problem.model.Problem;
import com.codeforge.backend.submission.dto.ProblemSubmissionStats;
import com.codeforge.backend.testcase.dto.TestCaseResponse;
import com.codeforge.backend.tag.dto.TagResponse;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record ProblemResponse(
        Long id,
        @JsonInclude(JsonInclude.Include.NON_NULL) Long revisionOf,
        String title,
        String createdBy,
        String slug,
        ProblemDifficulty difficulty,
        String description,
        Integer timeLimitMs,
        Integer memoryLimitMb,
        @JsonInclude(JsonInclude.Include.NON_NULL) Boolean spjEnabled,
        @JsonInclude(JsonInclude.Include.NON_NULL) String spjSource,
        ProblemStatus status,
        ProblemVisibility visibility,
        @JsonInclude(JsonInclude.Include.NON_NULL) String reviewNote,
        @JsonInclude(JsonInclude.Include.NON_NULL) UUID reviewToken,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<TagResponse> tags,
        List<TestCaseResponse> testCases,
        long acceptedSubmissionCount,
        long judgedSubmissionCount,
        BigDecimal acceptanceRate) {

    public static ProblemResponse from(Problem problem) {
        return from(problem, List.of(), false);
    }

    public static ProblemResponse from(
            Problem problem,
            List<TestCaseResponse> testCases) {
        return from(problem, testCases, false);
    }

    public static ProblemResponse from(
            Problem problem,
            List<TestCaseResponse> testCases,
            boolean includeAuthoringDetails) {
        return new ProblemResponse(
                problem.getId(),
                problem.getRevisionOf(),
                problem.getTitle(),
                problem.getCreatedBy() == null ? null : problem.getCreatedBy().getUsername(),
                problem.getProposedSlug() == null ? problem.getSlug() : problem.getProposedSlug(),
                problem.getDifficulty(),
                problem.getDescription(),
                problem.getTimeLimitMs(),
                problem.getMemoryLimitMb(),
                includeAuthoringDetails ? problem.isSpjEnabled() : null,
                includeAuthoringDetails ? problem.getSpjSource() : null,
                problem.getStatus(),
                problem.getVisibility(),
                includeAuthoringDetails ? problem.getReviewNote() : null,
                includeAuthoringDetails ? problem.getReviewToken() : null,
                problem.getCreatedAt(),
                problem.getUpdatedAt(),
                problem.getTags().stream().map(TagResponse::from).toList(),
                testCases,
                0,
                0,
                null);
    }

    public ProblemResponse withSubmissionStats(ProblemSubmissionStats stats) {
        if (stats == null) {
            return this;
        }

        return new ProblemResponse(
                id, revisionOf, title, createdBy, slug, difficulty, description, timeLimitMs, memoryLimitMb,
                spjEnabled, spjSource, status, visibility, reviewNote, reviewToken, createdAt, updatedAt, tags, testCases,
                stats.acceptedSubmissionCount(), stats.judgedSubmissionCount(),
                stats.acceptanceRate());
    }

}
