package com.codeforge.backend.submission.queue;

import com.codeforge.backend.judge.dto.JudgeResult;
import com.codeforge.backend.problem.repository.ProblemRepository;
import com.codeforge.backend.submission.repository.SubmissionRepository;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import static com.codeforge.backend.common.error.ErrorCode.*;
import static com.codeforge.backend.submission.enums.SubmissionStatus.*;

@Service
@Transactional
public class JudgeQueueService {
    private final SubmissionRepository submissions;
    private final ProblemRepository problems;
    private final JudgeQueueProperties settings;
    private final JdbcTemplate jdbc;

    public JudgeQueueService(SubmissionRepository submissions, ProblemRepository problems,
                             JudgeQueueProperties settings, JdbcTemplate jdbc) {
        this.submissions = submissions;
        this.problems = problems;
        this.settings = settings;
        this.jdbc = jdbc;
    }

    private OffsetDateTime now() {
        return jdbc.queryForObject("select current_timestamp", OffsetDateTime.class);
    }

    public Optional<JudgeJob> claim() {
        return submissions.claimNext().flatMap(s -> {
            var problem = problems.findByIdForTestCaseUpdate(s.getProblemId()).orElseThrow();
            String directory = problem.getActiveTestCaseDirectoryId();
            if (directory == null || directory.isBlank()) {
                s.finishJudging(FAILED, PROBLEM_TEST_CASES_NOT_READY, null);
                return Optional.empty();
            }
            var token = s.startJudging(directory, now(), settings.leaseSeconds());
            return Optional.of(new JudgeJob(s.getId(), token, s.getProblemId(), s.getLanguage(),
                    s.getSourceCode(), directory, problem.getTimeLimitMs(), problem.getMemoryLimitMb(),
                    problem.getActiveSpjSource()));
        });
    }

    public boolean complete(JudgeJob job, JudgeResult result, String input, String expected) {
        var current = submissions.lockCurrentAttempt(job.id(), job.token());
        if (current.isEmpty()) return false;
        var s = current.get();
        if (s.restartIfRequested(now())) return true;
        s.setVerdict(result.verdict());
        s.setExecutionTimeMs(result.executionTimeMs());
        s.setMemoryUsedKb(result.memoryUsedKb());
        s.setPassedTestCases(result.passedTestCases());
        s.setTotalTestCases(result.totalTestCases());
        s.setCompileOutput(result.compileOutput());
        s.setFailedTestCase(result.failedTestCase());
        s.setFailedInput(input);
        s.setFailedExpectedOutput(expected);
        s.setFailedOutput(result.failedOutput());
        s.finishJudging(COMPLETED, null, null);
        return true;
    }

    public void fail(JudgeJob job, RuntimeException error) {
        submissions.lockCurrentAttempt(job.id(), job.token()).ifPresent(s -> {
            if (s.restartIfRequested(now())) return;
            boolean transientError = error instanceof ResourceAccessException
                    || error instanceof HttpServerErrorException;
            if (transientError && s.getJudgeAttempts() < settings.maxAttempts()) {
                long delay = settings.retryDelayMs() * (s.getJudgeAttempts() == 1 ? 1 : 3);
                s.finishJudging(PENDING, null, now().plus(Duration.ofMillis(delay)));
            } else {
                s.finishJudging(FAILED, JUDGE_FAILED, null);
            }
        });
    }

    public int recoverExpired() {
        return jdbc.update("""
                update submissions
                set judge_attempts = case when rejudge_requested then 0 else judge_attempts end,
                    rejudge_requested = false,
                    test_case_directory_id = case when rejudge_requested then null else test_case_directory_id end,
                    status = case when not rejudge_requested and judge_attempts >= ? then 'FAILED' else 'PENDING' end,
                    error_message = case when not rejudge_requested and judge_attempts >= ? then ? else null end,
                    judge_token = null, judge_lease_until = null,
                    next_judge_at = current_timestamp, updated_at = current_timestamp
                where status = 'JUDGING' and judge_lease_until <= current_timestamp
                """, settings.maxAttempts(), settings.maxAttempts(), JUDGE_INTERRUPTED);
    }
}
