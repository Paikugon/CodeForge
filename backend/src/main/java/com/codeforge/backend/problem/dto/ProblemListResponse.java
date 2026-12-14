package com.codeforge.backend.problem.dto;

import com.codeforge.backend.problem.model.Problem;
import com.codeforge.backend.problem.enums.ProblemDifficulty;
import com.codeforge.backend.problem.enums.ProblemVisibility;
import com.codeforge.backend.problem.enums.ProblemStatus;
import com.codeforge.backend.submission.dto.ProblemSubmissionStats;
import com.codeforge.backend.tag.dto.TagResponse;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record ProblemListResponse(
        Long id,
        String title,
        Long createdById,
        String createdBy,
        String slug,
        Integer timeLimitMs,
        Integer memoryLimitMb,
        ProblemDifficulty difficulty,
        ProblemStatus status,
        ProblemVisibility visibility,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<TagResponse> tags,
        long acceptedSubmissionCount,
        long judgedSubmissionCount,
        BigDecimal acceptanceRate) {

    public ProblemListResponse(
            Long id,
            String title,
            Long createdById,
            String createdBy,
            String slug,
            Integer timeLimitMs,
            Integer memoryLimitMb,
            ProblemDifficulty difficulty,
            ProblemStatus status,
            ProblemVisibility visibility,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
        this(id, title, createdById, createdBy, slug, timeLimitMs, memoryLimitMb, difficulty, status, visibility,
                createdAt, updatedAt, List.of(), 0, 0, null);
    }

    public ProblemListResponse(
            Long id,
            String title,
            String slug,
            Integer timeLimitMs,
            Integer memoryLimitMb,
            ProblemDifficulty difficulty,
            ProblemStatus status,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
        this(id, title, null, null, slug, timeLimitMs, memoryLimitMb, difficulty, status, ProblemVisibility.PUBLIC,
                createdAt, updatedAt, List.of(), 0, 0, null);
    }

    public ProblemListResponse(
            Long id,
            String title,
            String slug,
            Integer timeLimitMs,
            Integer memoryLimitMb,
            ProblemDifficulty difficulty,
            ProblemStatus status,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt,
            long acceptedSubmissionCount,
            long judgedSubmissionCount,
            BigDecimal acceptanceRate) {
            this(id, title, null, null, slug, timeLimitMs, memoryLimitMb, difficulty, status, ProblemVisibility.PUBLIC,
                createdAt, updatedAt, List.of(), acceptedSubmissionCount,
                judgedSubmissionCount, acceptanceRate);
    }

    public ProblemListResponse withTags(List<TagResponse> tags) {
        return new ProblemListResponse(
                id, title, createdById, createdBy, slug, timeLimitMs, memoryLimitMb, difficulty, status, visibility,
                createdAt, updatedAt, tags, acceptedSubmissionCount,
                judgedSubmissionCount, acceptanceRate);
    }

    public ProblemListResponse withSubmissionStats(ProblemSubmissionStats stats) {
        if (stats == null) {
            return this;
        }

        return new ProblemListResponse(
                id, title, createdById, createdBy, slug, timeLimitMs, memoryLimitMb, difficulty, status, visibility,
                createdAt, updatedAt, tags, stats.acceptedSubmissionCount(),
                stats.judgedSubmissionCount(), stats.acceptanceRate());
    }

    public static ProblemListResponse from(Problem problem) {
        return new ProblemListResponse(
                problem.getId(),
                problem.getTitle(),
                problem.getCreatedBy() == null ? null : problem.getCreatedBy().getId(),
                problem.getCreatedBy() == null ? null : problem.getCreatedBy().getUsername(),
                problem.getSlug(),
                problem.getTimeLimitMs(),
                problem.getMemoryLimitMb(),
                problem.getDifficulty(),
                problem.getStatus(),
                problem.getVisibility(),
                problem.getCreatedAt(),
                problem.getUpdatedAt(),
                problem.getTags().stream().map(TagResponse::from).toList(),
                0,
                0,
                null);
    }
}
