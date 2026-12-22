package com.codeforge.backend.submission.queue;

import java.util.UUID;

public record JudgeJob(long id, UUID token, long problemId, String language, String source,
                       String directory, int timeLimitMs, int memoryLimitMb, String spjSource) {}
