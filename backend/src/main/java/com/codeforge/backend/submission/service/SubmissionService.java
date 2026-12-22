package com.codeforge.backend.submission.service;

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

    public SubmissionService(
            SubmissionRepository submissionRepository,
            ProblemRepository problemRepository,
            UserRepository userRepository) {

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

    void requeue(Submission submission) {
        switch (submission.getStatus()) {
            case PENDING, JUDGING -> throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "CODE_SUBMISSION_ALREADY_QUEUED");
            case COMPLETED, FAILED -> {
                var problem = problemRepository.findById(submission.getProblemId()).orElseThrow(() ->
                        new ResponseStatusException(NOT_FOUND, PROBLEM_NOT_FOUND));
                requireReady(problem, submission.getLanguage());
                submission.requeueForJudging(java.time.OffsetDateTime.now());
            }
        }
    }

    static void requireReady(Problem problem, String language) {
        if (!language.equalsIgnoreCase("cpp")
                && !language.equalsIgnoreCase("java")
                && !language.equalsIgnoreCase("python")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    UNSUPPORTED_LANGUAGE);
        }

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
