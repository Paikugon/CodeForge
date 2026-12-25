package com.codeforge.backend.submission;

import com.codeforge.backend.judge.dto.JudgeResult;
import com.codeforge.backend.judge.service.JudgeService;
import com.codeforge.backend.problem.model.Problem;
import com.codeforge.backend.problem.repository.ProblemRepository;
import com.codeforge.backend.submission.enums.SubmissionStatus;
import com.codeforge.backend.submission.enums.SubmissionVerdict;
import com.codeforge.backend.submission.model.Submission;
import com.codeforge.backend.submission.repository.SubmissionRepository;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.HttpServerErrorException;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:dispatcher;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "app.judge.queue.enabled=true",
        "app.judge.queue.poll-interval-ms=50",
        "app.judge.queue.retry-delay-ms=50"
})
class JudgeDispatcherTests {
    @Autowired ProblemRepository problems;
    @Autowired SubmissionRepository submissions;
    @MockitoBean JudgeService judge;

    @Test
    void workerPicksUpPersistedSubmissionAndRetriesServerErrorWithoutApiDispatch() {
        var problem = new Problem("Sum", "sum", "Add", 1000, 256);
        problem.setActiveTestCaseDirectoryId("sum_cases");
        problems.saveAndFlush(problem);
        when(judge.judge("cpp", "main", "sum_cases", 1000, 256, null))
                .thenThrow(new HttpServerErrorException(HttpStatus.SERVICE_UNAVAILABLE))
                .thenReturn(new JudgeResult(SubmissionVerdict.AC, 1, 2, 1, 1, null, null, null));
        long id = submissions.saveAndFlush(new Submission(problem.getId(), 1L, "cpp", "main")).getId();

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            var result = submissions.findById(id).orElseThrow();
            assertEquals(SubmissionStatus.COMPLETED, result.getStatus());
            assertEquals(SubmissionVerdict.AC, result.getVerdict());
            assertEquals(2, result.getJudgeAttempts());
            assertNotNull(result.getJudgeStartedAt());
            assertNull(result.getJudgeLeaseUntil());
        });
    }
}
