package com.codeforge.backend.submission.service;

import com.codeforge.backend.judge.dto.JudgeResult;
import com.codeforge.backend.judge.service.JudgeService;
import com.codeforge.backend.judge.service.TestCaseStorageService;
import com.codeforge.backend.submission.queue.JudgeJob;
import com.codeforge.backend.submission.queue.JudgeQueueService;
import com.codeforge.backend.testcase.service.SnapshotCleanupService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;


import java.io.IOException;

@Service
public class SubmissionJudgeService {

    private final JudgeQueueService queue;
    private final JudgeService judgeService;
    private final SnapshotCleanupService cleanupService;
    private static final Logger log = LoggerFactory.getLogger(SubmissionJudgeService.class);
    private final TestCaseStorageService storageService;

    public SubmissionJudgeService(JudgeQueueService queue, JudgeService judgeService,
            SnapshotCleanupService cleanupService, TestCaseStorageService storageService) {
        this.queue = queue;
        this.judgeService = judgeService;
        this.cleanupService = cleanupService;
        this.storageService = storageService;
    }

    public void judge(JudgeJob job) {
        JudgeResult result;
        try {
            result = judgeService.judge(job.language(), job.source(), job.directory(),
                    job.timeLimitMs(), job.memoryLimitMb(), job.spjSource());
        } catch (RuntimeException error) {
            log.warn("Judge request failed for submission {}", job.id(), error);
            queue.fail(job, error);
            return;
        }

        String input = null;
        String expected = null;
        if (result.failedTestCase() != null) {
            try {
                var stored = storageService.readTestCase(job.directory(), parseTestCaseId(result.failedTestCase()));
                input = stored.input();
                expected = stored.expectedOutput();
            } catch (IOException | IllegalArgumentException error) {
                log.warn("Cannot read failed test for submission {}", job.id(), error);
            }
        }

        if (queue.complete(job, result, input, expected)) {
            try {
                cleanupService.cleanupUnused(job.problemId(), job.directory());
            } catch (IOException | RuntimeException error) {
                log.warn("Cannot clean snapshot for submission {}", job.id(), error);
            }
        }
    }

    private Long parseTestCaseId(String testCase) {
        String fileName = testCase.substring(
                testCase.lastIndexOf('/') + 1);

        int extensionIndex = fileName.lastIndexOf('.');

        String id = extensionIndex > 0
                ? fileName.substring(0, extensionIndex)
                : fileName;

        return Long.valueOf(id);
    }
}
