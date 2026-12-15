package com.codeforge.backend.testcase.service;

import com.codeforge.backend.judge.service.TestCaseStorageService;
import com.codeforge.backend.problem.enums.ProblemStatus;
import com.codeforge.backend.problem.enums.SyncStatus;
import com.codeforge.backend.problem.model.Problem;
import com.codeforge.backend.problem.repository.ProblemRepository;
import com.codeforge.backend.problem.service.ProblemAccessService;
import com.codeforge.backend.problem.service.ProblemNotFoundException;
import com.codeforge.backend.testcase.model.TestCase;
import com.codeforge.backend.testcase.repository.TestCaseRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.codeforge.backend.common.error.ErrorCode.FORBIDDEN;
import static com.codeforge.backend.common.error.ErrorCode.PROBLEM_HAS_NO_TEST_CASES;
import static com.codeforge.backend.common.error.ErrorCode.TEST_CASES_ALREADY_SYNCED;

@Service
public class TestCaseSyncService {

    private final TestCaseRepository repository;
    private final TestCaseStorageService storageService;
    private final ProblemRepository problemRepository;
    private final SnapshotCleanupService cleanupService;
    private final long cooldownSeconds;
    private static final Logger log = LoggerFactory.getLogger(TestCaseSyncService.class);

    public TestCaseSyncService(
            TestCaseRepository repository,
            TestCaseStorageService storageService,
            ProblemRepository problemRepository,
            SnapshotCleanupService cleanupService,
            @Value("${judge.storage.sync-cooldown-seconds:60}") long cooldownSeconds) {

        this.repository = repository;
        this.storageService = storageService;
        this.problemRepository = problemRepository;
        this.cleanupService = cleanupService;
        this.cooldownSeconds = cooldownSeconds;
    }

    @Transactional(rollbackFor = IOException.class)
    public void syncProblem(Long problemId) throws IOException {
        Problem problem = problemRepository.findByIdForTestCaseUpdate(problemId)
                .orElseThrow(() -> new ProblemNotFoundException(problemId));
        syncSnapshot(problem);
    }

    @Transactional(noRollbackFor = IOException.class)
    public void retrySync(Long problemId, Authentication authentication) throws IOException {
        Problem problem = problemRepository.findByIdForTestCaseUpdate(problemId)
                .orElseThrow(() -> new ProblemNotFoundException(problemId));
        if (problem.isClassroomProblem() || !ProblemAccessService.canManageProblems(authentication)
                && !(problem.getStatus() == ProblemStatus.PUBLISHED
                        && ProblemAccessService.isOwner(problem, authentication))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, FORBIDDEN);
        }
        if (problem.getRevisionOf() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CODE_INVALID_PROBLEM_STATUS");
        }
        if (problem.isTestCasesSynced()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, TEST_CASES_ALREADY_SYNCED);
        }
        Instant lastSyncAt = problem.getLastSyncAt();
        Instant now = Instant.now();
        if (lastSyncAt != null && cooldownSeconds > 0) {
            Duration remaining = Duration.between(now, lastSyncAt.plusSeconds(cooldownSeconds));
            if (!remaining.isNegative() && !remaining.isZero()) {
                throw new TestCaseSyncCooldownException(
                        remaining.toSeconds() + (remaining.getNano() == 0 ? 0 : 1));
            }
        }
        syncSnapshot(problem);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, noRollbackFor = IOException.class)
    public void syncPublishedProblem(Long problemId) throws IOException {
        Problem problem = problemRepository.findByIdForTestCaseUpdate(problemId).orElse(null);
        if (problem != null && problem.getStatus() == ProblemStatus.PUBLISHED && !problem.isTestCasesSynced()) {
            syncSnapshot(problem);
        }
    }

    private void syncSnapshot(Problem problem) throws IOException {
        Long problemId = problem.getId();
        List<TestCase> testCases = repository
                .findByProblemIdOrderByOrderIndexAscIdAsc(problemId);

        if (testCases.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    PROBLEM_HAS_NO_TEST_CASES);
        }

        String oldDirectoryId = problem.getActiveTestCaseDirectoryId();
        String directoryId = storageService.getTestCaseDirectoryId(problemId)
                + "_" + UUID.randomUUID();
        try {
            Map<Long, String> expectedOutputs = new LinkedHashMap<>();
            for (TestCase testCase : testCases) {
                storageService.writeTestCase(
                        directoryId, testCase.getId(), testCase.getInput(), testCase.getExpectedOutput());
                expectedOutputs.put(testCase.getId(), testCase.getExpectedOutput());
            }
            storageService.writeInfo(directoryId, expectedOutputs, problem.isSpjEnabled());
        } catch (IOException | RuntimeException exception) {
            deleteUnusedSnapshot(directoryId);
            problem.finishTestCaseSync(SyncStatus.FAILED, Instant.now());
            throw exception;
        }

        cleanupOnRollback(directoryId);
        cleanupAfterCommit(problemId, oldDirectoryId);
        problem.setActiveTestCaseDirectoryId(directoryId);
        problem.setActiveSpjSource(problem.isSpjEnabled() ? problem.getSpjSource() : null);
        problem.finishTestCaseSync(SyncStatus.SYNCED, Instant.now());
    }

    private void deleteUnusedSnapshot(String directoryId) {
        try {
            storageService.deleteSnapshotDirectory(directoryId);
        } catch (IOException | RuntimeException exception) {
            log.warn("Failed to delete unused snapshot {}", directoryId, exception);
        }
    }

    private void cleanupOnRollback(String directoryId) {
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        if (status == STATUS_ROLLED_BACK) {
                            deleteUnusedSnapshot(directoryId);
                        }
                    }
                });
    }

    private void cleanupAfterCommit(
            Long problemId,
            String oldDirectoryId) {

        if (oldDirectoryId == null || oldDirectoryId.isBlank()) {
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {
                        try {
                            cleanupService.cleanupUnused(
                                    problemId,
                                    oldDirectoryId);

                        } catch (IOException | RuntimeException exception) {
                            log.warn(
                                    "Failed to clean old snapshot {} for problem {}",
                                    oldDirectoryId,
                                    problemId,
                                    exception);
                        }
                    }
                });
    }
}