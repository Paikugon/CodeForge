package com.codeforge.backend;

import com.codeforge.backend.problem.enums.ProblemStatus;
import com.codeforge.backend.problem.model.Problem;
import com.codeforge.backend.problem.repository.ProblemRepository;
import com.codeforge.backend.submission.service.SubmissionJudgeService;
import com.codeforge.backend.judge.service.JudgeService;
import com.codeforge.backend.judge.dto.JudgeResult;
import com.codeforge.backend.submission.enums.SubmissionVerdict;
import com.codeforge.backend.submission.queue.JudgeQueueService;
import org.springframework.web.client.ResourceAccessException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.datasource.url=jdbc:h2:mem:accounts;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
                "app.judge.run-cooldown-seconds=30"})
// Hibernate creates the H2 schema without the timestamp defaults from V1.
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS, statements = {
        "alter table users alter column created_at set default current_timestamp",
        "alter table users alter column updated_at set default current_timestamp"
})
class AccountApiTests {
    private static final String PASSWORD = "Initial123";
    private static final String EMAIL = "student@example.com";
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    @LocalServerPort int port;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired ProblemRepository problems;
    @MockitoBean JudgeService judge;
    @Autowired SubmissionJudgeService worker;
    @Autowired JudgeQueueService queue;
    private long id;
    private String token;

    private JsonNode call(int status, String method, String path, Object body, String jwt) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api" + path));
        if (jwt != null) request.header("Authorization", "Bearer " + jwt);
        request.header("Content-Type", "application/json").method(method, body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
        var response = CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(status, response.statusCode(), method + " " + path + " " + response.body());
        return response.body().isBlank() ? null : mapper.readTree(response.body());
    }

    private JsonNode register(int status, String username, String email, String password) throws Exception {
        return call(status, "POST", "/auth/register",
                Map.of("username", username, "email", email, "password", password), null);
    }

    private JsonNode login(int status, String email, String password) throws Exception {
        return call(status, "POST", "/auth/login", Map.of("email", email, "password", password), null);
    }

    @BeforeEach
    void setup() throws Exception {
        jdbc.update("delete from submissions");
        jdbc.update("delete from contest_entries");
        jdbc.update("delete from contest_problems");
        jdbc.update("delete from contests");
        jdbc.update("delete from problems");
        jdbc.update("delete from users");
        var user = register(201, "student", "Student@Example.com", PASSWORD);
        assertEquals(EMAIL, user.get("email").asString());
        assertEquals("USER", user.get("role").asString());
        id = user.get("id").asLong();
        token = login(200, EMAIL, PASSWORD).get("accessToken").asString();
    }

    private String admin() throws Exception {
        register(201, "admin", "admin@example.com", PASSWORD);
        jdbc.update("update users set role='ADMIN' where username='admin'");
        return login(200, "admin@example.com", PASSWORD).get("accessToken").asString();
    }

    @Test
    void rejectsDuplicateAccountsInvalidCredentialsAndLongUtf8Passwords() throws Exception {
        register(409, "student", "another@example.com", PASSWORD);
        register(409, "another", EMAIL, PASSWORD);
        register(400, "another", "bad-email", PASSWORD);
        register(400, "another", "another@example.com", "á".repeat(37));
        login(401, EMAIL, "incorrect");
        login(401, "unknown@example.com", PASSWORD);
        assertEquals(1, jdbc.queryForObject("select count(*) from users", Integer.class));
    }

    @Test
    void profileKeepsPrivateFieldsAndSupportsPartialUpdates() throws Exception {
        assertEquals("UP", call(200, "GET", "/health", null, token).get("status").asString());
        String me = "/users/profile/me";
        call(401, "GET", me, null, null);
        call(400, "PATCH", me, Map.of(), token);
        call(204, "PATCH", me, Map.of("displayName", "  Student A  ", "bio", "Hello"), token);
        call(204, "PATCH", me, Map.of("bio", ""), token);
        var profile = call(200, "GET", me, null, token);
        assertEquals(EMAIL, profile.get("email").asString());
        assertEquals("Student A", profile.get("displayName").asString());
        assertFalse(profile.hasNonNull("bio"));
        var guest = call(200, "GET", "/users/profile/" + id, null, null);
        assertEquals("Student A", guest.get("displayName").asString());
        for (String field : new String[]{"email", "role", "mustChangePassword", "passwordHash"})
            assertFalse(guest.hasNonNull(field), field);
    }

    @Test
    void adminResetRequiresPasswordChangeAndInvalidatesPreviousPassword() throws Exception {
        String reset = "/users/" + id + "/password";
        var temporary = Map.of("newPassword", "Temporary123");
        call(403, "PUT", reset, temporary, token);
        call(204, "PUT", reset, temporary, admin());
        login(401, EMAIL, PASSWORD);
        var session = login(200, EMAIL, "Temporary123");
        assertTrue(session.get("mustChangePassword").asBoolean());
        String jwt = session.get("accessToken").asString();
        call(400, "PUT", "/users/me/password", Map.of("currentPassword", PASSWORD, "newPassword", "Final1234"), jwt);
        call(204, "PUT", "/users/me/password", Map.of("currentPassword", "Temporary123", "newPassword", "Final1234"), jwt);
        login(401, EMAIL, "Temporary123");
        assertFalse(login(200, EMAIL, "Final1234").get("mustChangePassword").asBoolean());
    }

    @Test
    void onlyAdminsManageAccountsAndLastActiveAdminIsProtected() throws Exception {
        String admin = admin();
        String path = "/users/" + id;
        call(403, "GET", "/users", null, token);
        call(403, "PATCH", path, Map.of("role", "ADMIN"), token);
        var admins = call(200, "GET", "/users?role=ADMIN&size=1", null, admin);
        assertEquals(1, admins.get("totalElements").asInt());
        String last = "/users/" + admins.at("/content/0/id").asLong();
        call(409, "PATCH", last, Map.of("enabled", false), admin);
        call(409, "PATCH", last, Map.of("role", "USER"), admin);
        call(204, "PATCH", path, Map.of("enabled", false, "role", "PROBLEM_MANAGER"), admin);
        login(403, EMAIL, PASSWORD);
        var disabled = call(200, "GET", "/users?enabled=false&role=PROBLEM_MANAGER", null, admin);
        assertEquals(id, disabled.at("/content/0/id").asLong());
        call(204, "PATCH", path, Map.of("enabled", true), admin);
        login(200, EMAIL, PASSWORD);
    }

    private long publish() {
        var problem = new Problem("Sum", "sum", "Add", 1000, 256);
        problem.setStatus(ProblemStatus.PUBLISHED);
        problem.setActiveTestCaseDirectoryId("sum_cases");
        return problems.saveAndFlush(problem).getId();
    }

    @Test
    void publicSubmissionAppearsInHistoryButOnlyAuthorSeesCode() throws Exception {
        long problem = publish();
        String path = "/submissions";
        var body = Map.of("problemId", problem, "language", "python", "sourceCode", "print(42)");
        call(401, "POST", path, body, null);
        var created = call(201, "POST", path, body, token);
        long submission = created.get("id").asLong();
        assertEquals("PRACTICE", jdbc.queryForObject(
                "select submission_context from submissions where id=?", String.class, submission));
        assertEquals("PENDING", created.get("status").asString());
        String detail = path + "/" + submission;
        assertEquals("print(42)", call(200, "GET", detail, null, token).get("sourceCode").asString());
        jdbc.update("update submissions set failed_test_case='1', failed_input='secret', "
                + "failed_output='wrong', error_message='internal' where id=?", submission);
        assertEquals("secret", call(200, "GET", detail, null, token).at("/failedTestCase/input").asString());
        var anonymous = call(200, "GET", detail, null, null);
        assertFalse(anonymous.has("sourceCode"));
        for (String field : new String[]{"failedTestCase", "failedOutput", "errorMessage"}) {
            assertTrue(!anonymous.has(field) || anonymous.get(field).isNull());
        }
        String other = admin();
        assertFalse(call(200, "GET", detail, null, other).has("sourceCode"));
        assertEquals(0, call(200, "GET", path + "/me", null, other).get("totalElements").asInt());
        for (String list : new String[]{path, path + "/me"}) {
            var page = call(200, "GET", list + "?problemId=" + problem, null, token);
            assertEquals(submission, page.at("/content/0/id").asLong());
            assertFalse(page.at("/content/0").has("sourceCode"));
        }
        String unsolved = "/problems/" + id + "/unsolved";
        assertEquals(0, call(200, "GET", unsolved, null, token).get("totalElements").asInt());
        jdbc.update("update submissions set status='COMPLETED', verdict='WA' where id=?", submission);
        assertEquals(problem, call(200, "GET", unsolved, null, token).at("/content/0/id").asLong());
        jdbc.update("update submissions set verdict='AC' where id=?", submission);
        assertEquals(0, call(200, "GET", unsolved, null, token).get("totalElements").asInt());
    }

    @Test
    void rejectsInvalidSubmissionsAndQueuesValidOnes() throws Exception {
        var problem = new Problem("Sum", "sum", "Add", 1000, 256);
        long problemId = problems.saveAndFlush(problem).getId();
        String path = "/submissions";
        var body = Map.of("problemId", problemId, "language", "cpp", "sourceCode", "int main(){}");
        call(404, "POST", path, body, token);
        problem.setStatus(ProblemStatus.PUBLISHED);
        problems.saveAndFlush(problem);
        call(503, "POST", path, body, token);
        call(400, "POST", path, Map.of("problemId", problemId, "language", "unknown", "sourceCode", "x"), token);
        verifyNoInteractions(judge);
        assertEquals(0, jdbc.queryForObject("select count(*) from submissions", Integer.class));
        problem.setActiveTestCaseDirectoryId("sum_cases");
        problems.saveAndFlush(problem);
        var pending = call(201, "POST", path, body, token);
        var saved = call(200, "GET", path + "/" + pending.get("id").asLong(), null, token);
        assertEquals("PENDING", saved.get("status").asString());
        verifyNoInteractions(judge);
    }

    @Test
    void adminRejudgesSameRowAndDiscardsPreviousDiagnostics() throws Exception {
        long submission = enqueue();
        String path = "/submissions/" + submission + "/rejudge";
        String manager = admin();
        call(401, "POST", path, null, null);
        call(403, "POST", path, null, token);
        call(409, "POST", path, null, manager);
        var job = queue.claim().orElseThrow();
        call(409, "POST", path, null, manager);
        assertTrue(queue.complete(job, WA, "old", "old"));
        var created = jdbc.queryForObject("select created_at from submissions", String.class);
        call(204, "POST", path, null, manager);
        call(409, "POST", path, null, manager);
        assertEquals(created, jdbc.queryForObject("select created_at from submissions where id=? and status='PENDING' "
                + "and verdict is null and judge_attempts=0 and failed_input is null and execution_time_ms is null "
                + "and total_test_cases=0 and test_case_directory_id is null", String.class, submission));
        var retry = queue.claim().orElseThrow();
        assertEquals(submission, retry.id());
        assertEquals("main", retry.source());
        queue.fail(retry, new IllegalArgumentException());
        call(204, "POST", path, null, manager);
        assertTrue(queue.complete(queue.claim().orElseThrow(),
                new JudgeResult(SubmissionVerdict.AC, 1, 2, 1, 1, null, null, null), null, null));
        assertEquals("AC", jdbc.queryForObject("select verdict from submissions", String.class));
    }

    @Test
    void bulkRejudgeScopesAndDefersRunningJobs() throws Exception {
        var problem = publish();
        var body = Map.of("problemId", problem, "language", "cpp", "sourceCode", "main");
        for (int i = 0; i < 3; i++) call(201, "POST", "/submissions", body, token);
        var done = queue.claim().orElseThrow();
        queue.complete(done, WA, null, null);
        var running = queue.claim().orElseThrow();
        var manager = admin();
        String path = "/submissions/rejudge";
        var scope = Map.of("problemId", problem);
        call(403, "POST", path, scope, token);
        call(400, "POST", path, Map.of(), manager);
        call(400, "POST", path, Map.of("ids", java.util.List.of()), manager);
        call(404, "POST", path, Map.of("ids", java.util.List.of(done.id(), Long.MAX_VALUE)), manager);
        var result = call(200, "POST", path, scope, manager);
        for (String key : java.util.List.of("queued", "pending", "deferred"))
            assertEquals(1, result.get(key).asInt());
        queue.complete(running, WA, "obsolete", null);
        assertFalse(queue.complete(running, WA, null, null));
        assertEquals(3, jdbc.queryForObject("select count(*) from submissions where status='PENDING' and verdict is null", Integer.class));
        for (int i = 0; i < 3; i++) queue.complete(queue.claim().orElseThrow(), WA, null, null);
        assertEquals(1, call(200, "POST", path, Map.of("ids", java.util.List.of(done.id())), manager).get("queued").asInt());
    }

    @Test
    void concurrentWorkersClaimEachSubmissionOnce() throws Exception {
        var body = Map.of("problemId", publish(), "language", "cpp", "sourceCode", "main");
        for (int i = 0; i < 101; i++) call(201, "POST", "/submissions", body, token);
        var claimed = java.util.concurrent.ConcurrentHashMap.<Long>newKeySet();
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(4)) {
            var tasks = new java.util.ArrayList<java.util.concurrent.Future<?>>();
            for (int i = 0; i < 4; i++) tasks.add(pool.submit(() -> {
                while (true) {
                    var job = queue.claim();
                    if (job.isEmpty()) return;
                    assertTrue(claimed.add(job.get().id()));
                    assertTrue(queue.complete(job.get(), WA, null, null));
                }
            }));
            for (var task : tasks) task.get(30, java.util.concurrent.TimeUnit.SECONDS);
        }
        assertEquals(101, claimed.size());
        var result = call(200, "POST", "/submissions/rejudge", Map.of("problemId", body.get("problemId")), admin());
        assertEquals(101, result.get("queued").asInt());
        assertEquals(101, jdbc.queryForObject("select count(*) from submissions where status='PENDING'", Integer.class));
    }

    @Test
    void cooldownSharesRunAcrossContextsAndLeavesSubmitAvailable() throws Exception {
        var body = Map.of("language", "cpp", "sourceCode", "main");
        call(404, "POST", "/problems/999999/run", body, token);
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port
                + "/api/assignments/1/problems/1/run")).header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build();
        var response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(429, response.statusCode());
        assertTrue(response.headers().firstValueAsLong("Retry-After").orElseThrow() > 0);
        call(404, "POST", "/problems/999999/run", body, null);
        call(429, "POST", "/problems/999999/run", body, null);
        enqueue();
    }

    @Test
    void deferredRejudgeSurvivesErrorAndExpiredFinalLease() throws Exception {
        long submission = enqueue();
        var scope = Map.of("ids", java.util.List.of(submission));
        var manager = admin();
        var job = queue.claim().orElseThrow();
        call(200, "POST", "/submissions/rejudge", scope, manager);
        queue.fail(job, new IllegalArgumentException());
        var next = queue.claim().orElseThrow();
        call(200, "POST", "/submissions/rejudge", scope, manager);
        jdbc.update("update submissions set judge_lease_until=current_timestamp, judge_attempts=3");
        assertEquals(1, queue.recoverExpired());
        assertFalse(queue.complete(next, WA, null, null));
        assertTrue(queue.complete(queue.claim().orElseThrow(), WA, null, null));
        assertEquals(1, jdbc.queryForObject("select judge_attempts from submissions", Integer.class));
    }

    @Test
    void contestLifecycleScoringIsolationAndRejudge() throws Exception {
        long problem = publish();
        String manager = admin();
        var now = java.time.OffsetDateTime.now();
        var create = Map.of("title", "Round", "startsAt", now.plusHours(1).toString(),
                "endsAt", now.plusHours(2).toString(), "problemIds", java.util.List.of(problem));
        call(401, "GET", "/contests", null, null);
        call(403, "POST", "/contests", create, token);
        long contest = call(201, "POST", "/contests", create, manager).get("id").asLong();
        String path = "/contests/" + contest;
        assertEquals(1, call(200, "GET", "/contests", null, token).get("totalElements").asInt());
        assertEquals(0, call(200, "GET", path, null, token).get("problems").size());
        var code = Map.of("language", "cpp", "sourceCode", "main");
        String task = path + "/problems/" + problem;
        String submit = task + "/submissions";
        call(403, "POST", submit, code, token);
        call(204, "POST", path + "/register", null, token);
        call(204, "POST", path + "/register", null, token);
        call(409, "POST", submit, code, token);
        jdbc.update("update contests set starts_at=?", now.minusMinutes(5));
        call(404, "POST", path + "/problems/999999/submissions", code, token);
        long first = call(201, "POST", submit, code, token).get("id").asLong();
        queue.complete(queue.claim().orElseThrow(), WA, "hidden", "hidden");
        var detail = call(200, "GET", path + "/submissions/" + first, null, token);
        assertEquals("main", detail.get("sourceCode").asString());
        assertFalse(detail.toString().contains("hidden"));
        call(404, "GET", path + "/submissions/" + first, null, manager);
        call(404, "GET", "/submissions/" + first, null, token);
        call(201, "POST", submit, code, token);
        queue.complete(queue.claim().orElseThrow(), new JudgeResult(SubmissionVerdict.AC, 1, 2, 1, 1, null, null, null), null, null);
        assertEquals(2, call(200, "GET", submit, null, token).get("totalElements").asInt());
        assertEquals(0, call(200, "GET", "/submissions/me", null, token).get("totalElements").asInt());
        var score = call(200, "GET", path, null, token).at("/standings/0");
        assertEquals(1, score.get("solved").asInt());
        assertEquals(25, score.get("penalty").asInt());
        jdbc.update("update contests set ends_at=?", now.minusMinutes(1));
        call(409, "POST", submit, code, token);
        call(409, "POST", path + "/register", null, manager);
        call(403, "POST", task + "/rejudge", null, token);
        assertEquals(0, call(200, "POST", "/submissions/rejudge", Map.of("problemId", problem), manager).get("queued").asInt());
        assertEquals(2, call(200, "POST", task + "/rejudge", null, manager).get("queued").asInt());
        assertEquals(0, call(200, "GET", path, null, token).at("/standings/0/solved").asInt());
    }

    @Test
    void contestRanksByPenaltyAndIgnoresCompileErrorsAndAttemptsAfterAc() throws Exception {
        long problem = publish();
        String manager = admin();
        var now = java.time.OffsetDateTime.now();
        var create = Map.of("title", "Scoring", "startsAt", now.minusMinutes(10).toString(),
                "endsAt", now.plusHours(1).toString(), "problemIds", java.util.List.of(problem));
        String path = "/contests/" + call(201, "POST", "/contests", create, manager).get("id").asLong();
        String submit = path + "/problems/" + problem + "/submissions";
        var code = Map.of("language", "cpp", "sourceCode", "main");
        for (String actor : java.util.List.of(manager, token)) {
            call(204, "POST", path + "/register", null, actor);
            var first = actor.equals(manager) ? SubmissionVerdict.WA : SubmissionVerdict.CE;
            for (var verdict : java.util.List.of(first, SubmissionVerdict.AC, SubmissionVerdict.WA, SubmissionVerdict.AC)) {
                call(201, "POST", submit, code, actor);
                var result = new JudgeResult(verdict, 1, 2, 1, 1, null, null, null);
                assertTrue(queue.complete(queue.claim().orElseThrow(), result, null, null));
            }
        }
        var board = call(200, "GET", path, null, manager).get("standings");
        assertEquals(id, board.get(0).get("userId").asLong());
        assertEquals(1, board.get(0).get("solved").asInt());
        assertEquals(10, board.get(0).get("penalty").asInt());
        assertEquals(30, board.get(1).get("penalty").asInt());
        assertEquals(0, call(200, "GET", path + "?standings=false", null, token).get("standings").size());
    }

    private long enqueue() throws Exception {
        return call(201, "POST", "/submissions", Map.of("problemId", publish(), "language", "cpp",
                "sourceCode", "main"), token).get("id").asLong();
    }

    private static final JudgeResult WA = new JudgeResult(SubmissionVerdict.WA, 1, 2, 0, 1, null, null, null);

    @Test
    void retriesTransportFailureOnSameRowAndCompletesWrongAnswer() throws Exception {
        long submission = enqueue();
        when(judge.judge("cpp", "main", "sum_cases", 1000, 256, null))
                .thenThrow(new ResourceAccessException("timeout")).thenReturn(WA);
        worker.judge(queue.claim().orElseThrow());
        assertTrue(queue.claim().isEmpty());
        jdbc.update("update submissions set next_judge_at=current_timestamp");
        worker.judge(queue.claim().orElseThrow());
        assertTrue(queue.claim().isEmpty());
        assertEquals(1, jdbc.queryForObject("select count(*) from submissions", Integer.class));
        assertEquals(2, jdbc.queryForObject("select judge_attempts from submissions where id=? "
                + "and status='COMPLETED' and verdict='WA'", Integer.class, submission));
    }

    @Test
    void onlyExpiredLeaseCanBeRecoveredAndLateWorkerCannotOverwriteNewResult() throws Exception {
        enqueue();
        var first = queue.claim().orElseThrow();
        assertTrue(queue.claim().isEmpty());
        assertEquals(0, queue.recoverExpired());
        jdbc.update("update submissions set judge_lease_until=current_timestamp");
        assertEquals(1, queue.recoverExpired());
        var second = queue.claim().orElseThrow();
        assertNotEquals(first.token(), second.token());
        queue.fail(first, new IllegalStateException());
        assertFalse(queue.complete(first, WA, null, null));
        assertTrue(queue.complete(second, WA, null, null));
        assertFalse(queue.complete(second, WA, null, null));
    }

    @Test
    void limitsRetriesAndFailsPermanentErrorsImmediately() throws Exception {
        enqueue();
        for (int i = 1; i <= 3; i++) {
            jdbc.update("update submissions set next_judge_at=current_timestamp");
            queue.fail(queue.claim().orElseThrow(), new ResourceAccessException("timeout"));
        }
        assertTrue(queue.claim().isEmpty());
        assertEquals("FAILED", jdbc.queryForObject("select status from submissions", String.class));
        jdbc.update("update submissions set judge_attempts=0, status='PENDING'");
        queue.fail(queue.claim().orElseThrow(), new IllegalArgumentException("invalid"));
        assertEquals("FAILED", jdbc.queryForObject("select status from submissions", String.class));
    }
}
