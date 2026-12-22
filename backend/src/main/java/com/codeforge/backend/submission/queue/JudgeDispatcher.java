package com.codeforge.backend.submission.queue;

import com.codeforge.backend.submission.service.SubmissionJudgeService;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration
@ConditionalOnProperty(name = "app.judge.queue.enabled", matchIfMissing = true)
public class JudgeDispatcher {
    private final JudgeQueueProperties settings;
    private final JudgeQueueService queue;
    private final SubmissionJudgeService judge;

    public JudgeDispatcher(JudgeQueueProperties settings, JudgeQueueService queue, SubmissionJudgeService judge,
            @Value("${judge.server.connect-timeout-ms:5000}") long connectMs,
            @Value("${judge.server.read-timeout-ms:300000}") long readMs) {
        if (settings.leaseSeconds() * 1000 <= connectMs + readMs) {
            throw new IllegalArgumentException("Judge lease must exceed connect and read timeouts combined");
        }
        this.settings = settings;
        this.queue = queue;
        this.judge = judge;
    }

    @Bean
    ThreadPoolTaskScheduler judgeScheduler() {
        var scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(settings.workers() + 1);
        scheduler.setThreadNamePrefix("judge-");
        return scheduler;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        // Each fixed-delay task claims only when its previous HTTP request has finished.
        var scheduler = judgeScheduler();
        scheduler.scheduleWithFixedDelay(queue::recoverExpired, Duration.ofMillis(settings.recoveryIntervalMs()));
        for (int i = 0; i < settings.workers(); i++) {
            scheduler.scheduleWithFixedDelay(() -> queue.claim().ifPresent(judge::judge),
                    Duration.ofMillis(settings.pollIntervalMs()));
        }
    }
}
