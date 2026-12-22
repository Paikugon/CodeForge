package com.codeforge.backend.submission.queue;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("app.judge.queue")
public record JudgeQueueProperties(
        @DefaultValue("1") int workers,
        @DefaultValue("500") long pollIntervalMs,
        @DefaultValue("3") int maxAttempts,
        @DefaultValue("5000") long retryDelayMs,
        @DefaultValue("360") long leaseSeconds,
        @DefaultValue("10000") long recoveryIntervalMs) {
    public JudgeQueueProperties {
        if (workers < 1 || pollIntervalMs < 1 || maxAttempts < 1 || retryDelayMs < 1
                || leaseSeconds < 1 || recoveryIntervalMs < 1) {
            throw new IllegalArgumentException("Judge queue settings must be positive");
        }
    }
}
