package com.codeforge.backend.submission.model;

import com.codeforge.backend.submission.enums.SubmissionContext;
import com.codeforge.backend.submission.enums.SubmissionStatus;
import com.codeforge.backend.submission.enums.SubmissionVerdict;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "submissions")
public class Submission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "problem_id", nullable = false)
    private Long problemId;

    @Enumerated(EnumType.STRING)
    @Column(name = "submission_context", nullable = false, updatable = false, length = 20)
    private SubmissionContext context = SubmissionContext.PRACTICE;

    public SubmissionContext getContext() { return context; }

    @Column(name = "assignment_problem_id", updatable = false)
    private Long assignmentProblemId;
    @Column(updatable = false)
    private Boolean late;
    @Column(name = "attempt_number", updatable = false)
    private Integer attemptNumber;

    private Long contestId;

    public void enterContest(long id) {
        context = SubmissionContext.CONTEST;
        contestId = id;
    }

    public void assign(long linkId, boolean late, int attemptNumber) {
        this.context = SubmissionContext.ASSIGNMENT;
        this.assignmentProblemId = linkId;
        this.late = late;
        this.attemptNumber = attemptNumber;
    }

    public Long getAssignmentProblemId() { return assignmentProblemId; }
    public Boolean getLate() { return late; }
    public Integer getAttemptNumber() { return attemptNumber; }

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 30)
    private String language;

    @Column(name = "source_code", nullable = false, columnDefinition = "TEXT")
    private String sourceCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SubmissionStatus status = SubmissionStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private SubmissionVerdict verdict;

    @Column(name = "execution_time_ms")
    private Integer executionTimeMs;

    @Column(name = "memory_used_kb")
    private Integer memoryUsedKb;

    @Column(name = "passed_test_cases", nullable = false)
    private Integer passedTestCases = 0;

    @Column(name = "total_test_cases", nullable = false)
    private Integer totalTestCases = 0;

    @Column(name = "compile_output", columnDefinition = "TEXT")
    private String compileOutput;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "test_case_directory_id")
    private String testCaseDirectoryId;
    @Column(name = "failed_test_case")
    private String failedTestCase;
    @Column(name = "failed_input", columnDefinition = "TEXT")
    private String failedInput;

    @Column(name = "failed_expected_output", columnDefinition = "TEXT")
    private String failedExpectedOutput;

    @Column(name = "failed_output", columnDefinition = "TEXT")
    private String failedOutput;

    private Boolean originalAttemptCharged;
    private int judgeAttempts;
    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean rejudgeRequested;

    public void requestRejudgeAfterCurrentAttempt() {
        if (status != SubmissionStatus.JUDGING) throw new IllegalStateException();
        rejudgeRequested = true;
    }

    public boolean restartIfRequested(OffsetDateTime now) {
        if (!rejudgeRequested) return false;
        rejudgeRequested = false;
        judgeAttempts = 0;
        judgeStartedAt = null;
        testCaseDirectoryId = null;
        finishJudging(SubmissionStatus.PENDING, null, now);
        return true;
    }

    public void requeueForJudging(OffsetDateTime now) {
        if (status != SubmissionStatus.COMPLETED && status != SubmissionStatus.FAILED) {
            throw new IllegalStateException("Submission is already queued");
        }
        if (context == SubmissionContext.ASSIGNMENT && originalAttemptCharged == null) {
            originalAttemptCharged = status != SubmissionStatus.FAILED && verdict != SubmissionVerdict.SE;
        }
        status = SubmissionStatus.PENDING;
        verdict = null;
        executionTimeMs = memoryUsedKb = null;
        passedTestCases = totalTestCases = 0;
        compileOutput = errorMessage = null;
        failedTestCase = failedInput = failedExpectedOutput = failedOutput = null;
        testCaseDirectoryId = null;
        judgeAttempts = 0;
        judgeStartedAt = judgeLeaseUntil = null;
        judgeToken = null;
        nextJudgeAt = now;
    }

    @Column(insertable = false, columnDefinition = "timestamp with time zone default current_timestamp")
    private OffsetDateTime nextJudgeAt;
    private OffsetDateTime judgeStartedAt;
    private OffsetDateTime judgeLeaseUntil;
    private UUID judgeToken;

    public OffsetDateTime getJudgeStartedAt() { return judgeStartedAt; }
    public OffsetDateTime getJudgeLeaseUntil() { return judgeLeaseUntil; }
    public int getJudgeAttempts() { return judgeAttempts; }

    public UUID startJudging(String directory, OffsetDateTime now, long leaseSeconds) {
        status = SubmissionStatus.JUDGING;
        testCaseDirectoryId = directory;
        judgeStartedAt = now;
        judgeLeaseUntil = now.plusSeconds(leaseSeconds);
        judgeAttempts++;
        judgeToken = UUID.randomUUID();
        return judgeToken;
    }

    public void finishJudging(SubmissionStatus outcome, String error, OffsetDateTime retryAt) {
        status = outcome;
        errorMessage = error;
        judgeToken = null;
        judgeLeaseUntil = null;
        if (retryAt != null) nextJudgeAt = retryAt;
    }

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public Submission() {
    }

    public Submission(Long problemId, Long userId, String language, String sourceCode) {
        this.problemId = problemId;
        this.userId = userId;
        this.language = language;
        this.sourceCode = sourceCode;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getId() {
        return id;
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public Long getProblemId() {
        return problemId;
    }

    public String getLanguage() {
        return language;
    }

    public void setProblemId(Long problemId) {
        this.problemId = problemId;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public void setSourceCode(String sourceCode) {
        this.sourceCode = sourceCode;
    }

    public void setStatus(SubmissionStatus status) {
        this.status = status;
    }

    public SubmissionStatus getStatus() {
        return status;
    }

    public SubmissionVerdict getVerdict() {
        return verdict;
    }

    public Integer getExecutionTimeMs() {
        return executionTimeMs;
    }

    public Integer getMemoryUsedKb() {
        return memoryUsedKb;
    }

    public Integer getPassedTestCases() {
        return passedTestCases;
    }

    public Integer getTotalTestCases() {
        return totalTestCases;
    }

    public String getCompileOutput() {
        return compileOutput;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setVerdict(SubmissionVerdict verdict) {
        this.verdict = verdict;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public void setExecutionTimeMs(Integer executionTimeMs) {
        this.executionTimeMs = executionTimeMs;
    }

    public void setMemoryUsedKb(Integer memoryUsedKb) {
        this.memoryUsedKb = memoryUsedKb;
    }

    public void setPassedTestCases(Integer passedTestCases) {
        this.passedTestCases = passedTestCases;
    }

    public void setTotalTestCases(Integer totalTestCases) {
        this.totalTestCases = totalTestCases;
    }

    public void setCompileOutput(String compileOutput) {
        this.compileOutput = compileOutput;
    }

    public String getFailedTestCase() {
        return failedTestCase;
    }

    public void setFailedTestCase(String failedTestCase) {
        this.failedTestCase = failedTestCase;
    }

    public String getFailedOutput() {
        return failedOutput;
    }

    public void setFailedOutput(String failedOutput) {
        this.failedOutput = failedOutput;
    }

    public String getFailedInput() {
        return failedInput;
    }

    public void setFailedInput(String failedInput) {
        this.failedInput = failedInput;
    }

    public String getFailedExpectedOutput() {
        return failedExpectedOutput;
    }

    public void setFailedExpectedOutput(String failedExpectedOutput) {
        this.failedExpectedOutput = failedExpectedOutput;
    }

    public String getTestCaseDirectoryId() {
        return testCaseDirectoryId;
    }

    public void setTestCaseDirectoryId(String testCaseDirectoryId) {
        this.testCaseDirectoryId = testCaseDirectoryId;
    }
}
