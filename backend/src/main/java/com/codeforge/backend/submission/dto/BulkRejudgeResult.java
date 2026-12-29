package com.codeforge.backend.submission.dto;

public record BulkRejudgeResult(int queued, int deferred, int pending) {}
