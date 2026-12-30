package com.codeforge.backend.submission.service;

import com.codeforge.backend.submission.dto.BulkRejudgeRequest;
import com.codeforge.backend.submission.dto.BulkRejudgeResult;
import com.codeforge.backend.problem.enums.ProblemStatus;
import com.codeforge.backend.problem.model.Problem;
import com.codeforge.backend.problem.repository.ProblemRepository;
import com.codeforge.backend.submission.dto.SubmissionRequest;
import com.codeforge.backend.submission.dto.SubmissionListResponse;
import com.codeforge.backend.submission.dto.SubmissionResponse;
import com.codeforge.backend.submission.dto.FailedTestCaseResponse;
import com.codeforge.backend.submission.enums.SubmissionVerdict;
import com.codeforge.backend.submission.model.Submission;
import com.codeforge.backend.submission.repository.SubmissionRepository;
import com.codeforge.backend.user.repository.UserRepository;

import jakarta.persistence.EntityManager;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static com.codeforge.backend.submission.service.SubmissionVisibilityPolicy.Viewer;
import static org.springframework.http.HttpStatus.NOT_FOUND;

import static com.codeforge.backend.common.error.ErrorCode.*;

@Service
public class SubmissionService {

    private final SubmissionRepository submissionRepository;
    private final ProblemRepository problemRepository;
    private final UserRepository userRepository;
    private final EntityManager entityManager;

    public SubmissionService(
            SubmissionRepository submissionRepository,
            ProblemRepository problemRepository,
            UserRepository userRepository, EntityManager entityManager) {
        this.entityManager = entityManager;

        this.submissionRepository = submissionRepository;
        this.problemRepository = problemRepository;
        this.userRepository = userRepository;
    }

    public SubmissionResponse create(SubmissionRequest request, long userId) {
        Problem problem = problemRepository.findById(request.problemId())
                .filter(p -> !p.isClassroomProblem() && p.getRevisionOf() == null && p.getStatus() == ProblemStatus.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        PROBLEM_NOT_FOUND));

        requireReady(problem, request.language());
        Submission submission = new Submission(request.problemId(), userId, request.language(), request.sourceCode());
        return toResponse(submissionRepository.saveAndFlush(submission), Viewer.OWNER);
    }

    @Transactional
    public void rejudge(long id) {
        requeue(submissionRepository.lockPractice(id).orElseThrow(() ->
                new ResponseStatusException(NOT_FOUND, SUBMISSION_NOT_FOUND)));
    }

    @Transactional
    public BulkRejudgeResult bulk(Long room, BulkRejudgeRequest request) {
        return bulkInScope(null, room, request);
    }

    @Transactional
    public BulkRejudgeResult rejudgeContest(long contest, long problem) {
        return bulkInScope(contest, null, new BulkRejudgeRequest(problem, null, null));
    }

    private BulkRejudgeResult bulkInScope(Long contest, Long room, BulkRejudgeRequest request) {
        var ids = request.ids();
        if ((room == null && request.assignmentId() != null)
                || (ids == null && request.problemId() == null && request.assignmentId() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CODE_INVALID_REJUDGE_SCOPE");
        }
        int queued = 0, deferred = 0, pending = 0;
        long after = 0;
        var page = PageRequest.of(0, 100);
        // Bound the scan even when users keep submitting during the rejudge.
        long last = submissionRepository.lastSubmissionId();
        while (after < last) {
            var batch = submissionRepository.lockBatch(contest, room, request.assignmentId(), request.problemId(),
                    ids != null, ids == null ? Set.of(0L) : ids, after, last, page);
            for (var submission : batch) {
                after = submission.getId();
                switch (submission.getStatus()) {
                    case PENDING -> pending++;
                    case JUDGING -> {
                        checkReady(submission);
                        submission.requestRejudgeAfterCurrentAttempt();
                        deferred++;
                    }
                    case COMPLETED, FAILED -> {
                        requeue(submission);
                        queued++;
                    }
                }
            }
            if (batch.size() < page.getPageSize()) break;
            // Release loaded sources and diagnostics while keeping the batch atomic.
            entityManager.flush();
            entityManager.clear();
        }
        if (ids != null && queued + deferred + pending != ids.size()) {
            throw new ResponseStatusException(NOT_FOUND, SUBMISSION_NOT_FOUND);
        }
        return new BulkRejudgeResult(queued, deferred, pending);
    }

    private void checkReady(Submission submission) {
        var problem = problemRepository.findById(submission.getProblemId()).orElseThrow(() ->
                new ResponseStatusException(NOT_FOUND, PROBLEM_NOT_FOUND));
        requireReady(problem, submission.getLanguage());
    }

    void requeue(Submission submission) {
        switch (submission.getStatus()) {
            case PENDING, JUDGING -> throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "CODE_SUBMISSION_ALREADY_QUEUED");
            case COMPLETED, FAILED -> {
                checkReady(submission);
                submission.requeueForJudging(java.time.OffsetDateTime.now());
            }
        }
    }

    public static void requireReady(Problem problem, String language) {
        if (!language.equalsIgnoreCase("cpp")
                && !language.equalsIgnoreCase("java")
                && !language.equalsIgnoreCase("python")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    UNSUPPORTED_LANGUAGE);
        }

        requireTests(problem);
    }

    public static void requireTests(Problem problem) {
        String directoryId = problem.getActiveTestCaseDirectoryId();
        if (directoryId == null || directoryId.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    PROBLEM_TEST_CASES_NOT_READY);
        }

    }

    @Transactional(readOnly = true)
    public SubmissionResponse getById(Long id, long userId) {
        Submission submission = submissionRepository.findVisibleById(id, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        NOT_FOUND, SUBMISSION_NOT_FOUND));
        boolean isOwner = Long.valueOf(userId).equals(submission.getUserId());
        return toResponse(submission, isOwner ? Viewer.OWNER : Viewer.PUBLIC);
    }

    @Transactional(readOnly = true)
    public Page<SubmissionListResponse> getAll(
            Long problemId,
            Pageable pageable) {
        return submissionRepository.findSummaries(false, null, problemId, null, pageable);
    }

    public SubmissionResponse ownerResponse(Submission submission) {
        return toResponse(submission, Viewer.OWNER);
    }

    SubmissionResponse toResponse(Submission submission, Viewer viewer) {
        var visibility = SubmissionVisibilityPolicy.forViewer(submission, viewer);
        String username = userRepository.findById(submission.getUserId())
                .map(user -> user.getUsername())
                .orElseThrow(() -> new IllegalStateException(
                        "User not found for submission: " + submission.getId()));

        return new SubmissionResponse(
                submission.getId(),
                submission.getUserId(),
                username,
                submission.getProblemId(),
                submission.getLanguage(),
                visibility.source() ? submission.getSourceCode() : null,
                submission.getStatus(),
                submission.getVerdict(),
                submission.getExecutionTimeMs(),
                submission.getMemoryUsedKb(),
                submission.getPassedTestCases(),
                submission.getTotalTestCases(),
                submission.getCompileOutput(),
                visibility.judgeError() ? submission.getErrorMessage() : null,
                visibility.failedTest() ? submission.getFailedOutput() : null,
                visibility.failedTest() ? toFailedTestCaseResponse(submission) : null,
                submission.getCreatedAt(),
                submission.getUpdatedAt(),
                submission.getAssignmentProblemId(), submission.getLate(), submission.getAttemptNumber());
    }

    private FailedTestCaseResponse toFailedTestCaseResponse(
            Submission submission) {

        if (submission.getFailedTestCase() == null) {
            return null;
        }

        return new FailedTestCaseResponse(
                submission.getFailedTestCase(),
                submission.getFailedInput(),
                submission.getFailedExpectedOutput(),
                submission.getFailedOutput());
    }

    @Transactional(readOnly = true)
    public Page<SubmissionListResponse> getMine(
            long userId,
            Long problemId,
            SubmissionVerdict verdict,
            Pageable pageable) {

        return submissionRepository.findSummaries(true, userId, problemId, verdict, pageable);
    }

    @Transactional(readOnly = true)
    public Page<SubmissionListResponse> getByUserId(
            long userId,
            Long problemId,
            SubmissionVerdict verdict,
            Pageable pageable) {
        return submissionRepository.findSummaries(false, userId, problemId, verdict, pageable);
    }
}
