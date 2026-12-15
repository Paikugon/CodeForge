package com.codeforge.backend.assignment;

import com.codeforge.backend.problem.enums.ProblemStatus;
import com.codeforge.backend.problem.model.Problem;
import com.codeforge.backend.problem.repository.ProblemRepository;
import com.codeforge.backend.testcase.model.TestCase;
import com.codeforge.backend.testcase.repository.TestCaseRepository;
import com.codeforge.backend.user.repository.UserRepository;
import com.codeforge.backend.submission.repository.SubmissionRepository;
import com.codeforge.backend.submission.service.SubmissionJudgeService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.net.URI;
import java.net.http.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.jdbc.Sql;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:assignment;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@Sql(statements = {"drop table assignment_languages", "drop table assignment_recipients",
        "drop table assignment_problems", "drop table assignments"}, executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
@Sql(scripts = "/db/migration/V29__create_assignments.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
@Sql(statements = {"alter table submissions drop column assignment_problem_id",
        "alter table submissions drop column late", "alter table submissions drop column attempt_number"},
        executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
@Sql(scripts = "/db/migration/V30__assignment_submissions.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class AssignmentApiTests {
    @MockitoBean private SubmissionJudgeService judge;
    @Autowired private SubmissionRepository submissions;
    @LocalServerPort private int port;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtEncoder encoder;
    @Autowired private ObjectMapper mapper;
    @Autowired private ProblemRepository problems;
    @Autowired private TestCaseRepository cases;
    @Autowired private UserRepository users;
    private final HttpClient client = HttpClient.newHttpClient();
    private String owner, learner, other, classroom, list;
    private long learnerId, otherId, privateId, publicId;

    private JsonNode call(int status, String method, String path, Object body, String token) throws Exception {
        var result = send(method, "/api" + path, body, token);
        assertEquals(status, result.statusCode(), method + " " + path + " " + result.body());
        return result.body().isBlank() ? null : mapper.readTree(result.body());
    }

    private long userId(String name) {
        return jdbc.queryForObject("select id from users where username=?", Long.class, name);
    }

    @BeforeEach
    void setup() throws Exception {
        for (String table : List.of("submissions", "assignments", "classroom_audit_logs", "classroom_members",
                "classrooms", "test_cases", "problems", "users")) {
            jdbc.update("delete from " + table);
        }
        owner = token("owner", "USER");
        learner = token("learner", "USER");
        other = token("other", "ADMIN");
        learnerId = userId("learner");
        otherId = userId("other");
        var room = call(201, "POST", "/classrooms", Map.of("name", "Algorithms", "visibility", "PUBLIC",
                "joinPolicy", "OPEN"), owner);
        classroom = "/classrooms/" + room.get("id").asLong();
        list = classroom + "/assignments";
        call(200, "POST", classroom + "/join", null, learner);
        call(200, "POST", classroom + "/join", null, other);
        var p = new Problem("Secret", "secret", "Private statement", 1000, 256);
        p.setCreatedBy(users.findById(userId("owner")).orElseThrow());
        p.assignToClassroom(room.get("id").asLong());
        p.setActiveTestCaseDirectoryId("test_private");
        p.setStatus(ProblemStatus.READY);
        privateId = problems.saveAndFlush(p).getId();
        cases.saveAndFlush(new TestCase(privateId, "sample", "example", true, 0));
        cases.saveAndFlush(new TestCase(privateId, "hidden", "secret answer", false, 1));
        var shared = new Problem("Shared", "shared", "Public statement", 1000, 256);
        shared.setActiveTestCaseDirectoryId("test_public");
        shared.setStatus(ProblemStatus.PUBLISHED);
        publicId = problems.saveAndFlush(shared).getId();
    }

    private Map<String, Object> payload() {
        var body = new HashMap<String, Object>();
        body.put("title", "Week 1");
        body.put("description", "Instructions");
        body.put("problems", List.of(Map.of("problemId", privateId, "points", 60),
                Map.of("problemId", publicId, "points", 40)));
        body.put("languages", List.of("CPP", "PYTHON"));
        body.put("maxAttempts", 3);
        return body;
    }

    private String create(Map<String, Object> body) throws Exception {
        return "/assignments/" + call(201, "POST", list, body, owner).get("id").asLong();
    }

    @Test
    void selectedLearnerOnlySeesAssignedProblemsAndSamples() throws Exception {
        var input = payload();
        input.put("audience", "SELECTED_MEMBERS");
        input.put("recipientIds", List.of(learnerId));
        var path = create(input);
        String problem = path + "/problems/" + privateId;
        call(404, "GET", path, null, learner);
        call(404, "GET", problem, null, learner);
        call(204, "POST", path + "/publish", null, owner);
        call(404, "GET", path, null, other);
        call(404, "GET", problem, null, other);
        assertEquals(0, call(200, "GET", list, null, other).get("totalElements").asInt());
        var result = call(200, "GET", path, null, learner);
        assertEquals(100, result.get("totalPoints").asLong());
        assertEquals(3, result.get("maxAttempts").asInt());
        assertEquals(2, result.get("languages").size());
        assertFalse(result.has("recipientIds"));
        assertEquals(privateId, result.at("/problems/0/problemId").asLong());
        var detail = call(200, "GET", problem, null, learner);
        assertEquals(1, detail.get("testCases").size());
        assertFalse(detail.toString().contains("secret answer"));
        assertFalse(detail.has("spjSource"));
        call(404, "GET", "/problems/" + privateId, null, learner);
        call(404, "GET", path + "/problems/999999", null, learner);
        call(204, "POST", classroom + "/leave", null, learner);
        call(403, "GET", problem, null, learner);
    }

    @Test
    void scheduleAndPaginationDoNotDiscloseDraftsOrFutureContent() throws Exception {
        var input = payload();
        input.put("opensAt", Instant.now().plusSeconds(86400).toString());
        var path = create(input);
        call(204, "POST", path + "/publish", null, owner);
        create(payload());
        var scheduled = call(200, "GET", path, null, learner);
        assertEquals("SCHEDULED", scheduled.get("status").asString());
        assertFalse(scheduled.has("description"));
        assertFalse(scheduled.has("problems"));
        call(404, "GET", path + "/problems/" + privateId, null, learner);
        call(200, "GET", path + "/problems/" + privateId, null, owner);
        call(409, "POST", path + "/close", null, owner);
        assertEquals(1, call(200, "GET", list + "?size=1", null, learner).get("totalElements").asInt());
        assertEquals(2, call(200, "GET", list + "?size=1", null, owner).get("totalElements").asInt());
        call(400, "GET", list + "?size=101", null, learner);
        call(401, "GET", list, null, null);
    }

    @Test
    void checksManagerRoleAndOwnershipEvenForSystemAdmin() throws Exception {
        call(403, "POST", list, payload(), other);
        String role = classroom + "/members/" + otherId + "/role";
        call(204, "PATCH", role, Map.of("role", "ASSISTANT"), owner);
        var path = create(payload());
        call(200, "GET", path, null, other);
        call(403, "POST", path + "/publish", null, other);
        call(403, "GET", classroom + "/problems", null, other);
        call(204, "PATCH", role, Map.of("role", "TEACHER"), owner);
        assertEquals(1, call(200, "GET", classroom + "/problems?status=READY", null, other)
                .get("totalElements").asInt());
        call(204, "POST", path + "/publish", null, other);
        call(201, "POST", list, payload(), other);
        var second = call(201, "POST", "/classrooms", Map.of("name", "Another"), owner);
        call(404, "POST", "/classrooms/" + second.get("id").asLong() + "/assignments", payload(), owner);
        var input = payload();
        input.put("problems", List.of(Map.of("problemId", publicId, "points", 10)));
        call(201, "POST", list, input, other);
        call(204, "POST", classroom + "/archive", null, owner);
        call(409, "PUT", path, input, owner);
        call(409, "DELETE", path, null, owner);
    }

    @Test
    void validatesInputsAndProtectsReferencedProblems() throws Exception {
        var input = payload();
        input.put("allowLate", true);
        call(400, "POST", list, input, owner);
        input.remove("allowLate");
        input.put("audience", "SELECTED_MEMBERS");
        input.put("recipientIds", List.of(userId("owner")));
        call(400, "POST", list, input, owner);
        input.put("recipientIds", List.of(learnerId));
        var path = create(input);
        call(409, "POST", "/problems/" + privateId + "/reopen-draft", null, owner);
        call(409, "DELETE", "/problems/" + privateId, null, owner);
        var item = Map.of("problemId", publicId, "points", 30);
        input.put("problems", List.of(item, item));
        call(400, "PUT", path, input, owner);
        input.put("problems", List.of(item));
        assertEquals(30, call(200, "PUT", path, input, owner).get("totalPoints").asInt());
        call(204, "POST", "/problems/" + privateId + "/reopen-draft", null, owner);
        call(404, "POST", list, payload(), owner);
        call(204, "POST", classroom + "/leave", null, learner);
        call(400, "POST", path + "/publish", null, owner);
        call(204, "DELETE", path, null, owner);
        call(404, "GET", path, null, owner);
    }

    @Test
    void handlesPublishingClosingReopeningAndArchiving() throws Exception {
        var path = create(Map.of("title", "Empty"));
        call(400, "POST", path + "/publish", null, owner);
        call(200, "PUT", path, payload(), owner);
        call(204, "POST", path + "/publish", null, owner);
        call(409, "POST", path + "/publish", null, owner);
        for (String action : List.of("close", "reopen", "close", "archive")) {
            call(204, "POST", path + "/" + action, null, owner);
        }
        call(409, "PUT", path, payload(), owner);
        var result = call(200, "GET", path, null, learner);
        assertEquals("ARCHIVED", result.get("status").asString());
    }

    @Test
    void deletedClassroomsReleaseSharedProblemsAndHideLocalOnes() throws Exception {
        var path = create(payload());
        call(204, "POST", path + "/publish", null, owner);
        call(204, "POST", classroom + "/archive", null, owner);
        call(409, "POST", "/problems/" + privateId + "/reopen-draft", null, owner);
        call(204, "DELETE", classroom, null, owner);
        call(404, "GET", path, null, learner);
        call(404, "POST", "/problems/" + privateId + "/reopen-draft", null, owner);
        call(204, "DELETE", "/problems/" + publicId, null, other);
    }

    private static final Map<String, String> CODE = Map.of("language", "cpp", "sourceCode", "int main(){}");

    @Test
    void classAcForSharedProblemCountsInStatsAndPersonalHistoryOnly() throws Exception {
        String path = create(payload());
        call(204, "POST", path + "/publish", null, owner);
        String history = classroom + "/submissions";
        var result = call(201, "POST", path + "/problems/" + publicId + "/submissions", CODE, learner);
        long id = result.get("id").asLong();
        org.mockito.Mockito.verify(judge).judge(id);
        jdbc.update("update submissions set status='COMPLETED', verdict='AC' where id=?", id);
        call(200, "GET", "/submissions/" + id, null, learner);
        call(404, "GET", "/submissions/" + id, null, other);
        call(404, "GET", "/submissions/" + id, null, null);
        assertEquals(1, call(200, "GET", "/submissions/me", null, learner).get("totalElements").asInt());
        assertEquals(0, call(200, "GET", "/submissions", null, null).get("totalElements").asInt());
        assertEquals(1, call(200, "GET", "/problems/me/solved", null, learner).get("totalElements").asInt());
        assertEquals(1, call(200, "GET", "/problems/" + learnerId + "/solved?difficulty=EASY&size=1",
                null, null).get("totalElements").asInt());
        var profile = call(200, "GET", "/users/profile/" + learnerId, null, null);
        assertEquals(1, profile.get("submissionCount").asInt());
        assertEquals(1, profile.get("acceptedSubmissionCount").asInt());
        assertEquals(1, profile.get("solvedCount").asInt());
        var detail = call(200, "GET", "/problems/" + publicId, null, null);
        assertEquals(1, detail.get("judgedSubmissionCount").asInt());
        assertEquals(100, detail.get("acceptanceRate").asInt());
        var practice = new HashMap<String, Object>(CODE);
        practice.put("problemId", publicId);
        long free = call(201, "POST", "/submissions", practice, learner).get("id").asLong();
        jdbc.update("update submissions set status='COMPLETED', verdict='WA' where id=?", free);
        assertEquals(50, call(200, "GET", "/problems/" + publicId, null, null).get("acceptanceRate").asInt());
        assertEquals(2, call(200, "GET", "/submissions/me?size=1", null, learner).get("totalElements").asInt());
        assertEquals(0, submissions.countUnsolvedProblemsByUserId(learnerId));
        assertEquals(0, call(200, "GET", "/problems/me/unsolved", null, learner).get("totalElements").asInt());
        var feed = call(200, "GET", "/submissions?problemId=" + publicId + "&size=1", null, null);
        assertEquals(1, feed.get("totalElements").asInt());
        assertEquals(free, feed.at("/content/0/id").asLong());
        call(404, "GET", history + "/" + free, null, learner);
        assertEquals(id, call(200, "GET", history + "?size=1", null, owner).at("/content/0/id").asLong());
        assertEquals(0, call(200, "GET", history + "?userId=" + learnerId, null, other).get("totalElements").asInt());
        call(404, "GET", history + "/" + id, null, other);
        for (var who : List.of(owner, learner)) {
            assertEquals(CODE.get("sourceCode"), call(200, "GET", history + "/" + id, null, who)
                    .get("sourceCode").asString());
        }
        jdbc.update("update problems set status='DISABLED' where id=?", publicId);
        call(404, "GET", "/submissions/" + free, null, learner);
        call(404, "POST", "/submissions", practice, other);
        assertEquals(0, call(200, "GET", "/submissions", null, null).get("totalElements").asInt());
        call(204, "POST", classroom + "/leave", null, learner);
        call(403, "GET", history + "/" + id, null, learner);
    }

    @Test
    void enforcesAssignmentRulesAndPreservesAttempts() throws Exception {
        var input = payload();
        input.put("maxAttempts", 1);
        input.put("allowLate", true);
        input.put("dueAt", Instant.now().minusSeconds(60).toString());
        input.put("audience", "SELECTED_MEMBERS");
        input.put("recipientIds", List.of(learnerId));
        String path = create(input);
        String submit = path + "/problems/" + privateId + "/submissions";
        call(404, "POST", submit, CODE, learner);
        call(204, "POST", path + "/publish", null, owner);
        call(404, "POST", submit, CODE, other);
        call(403, "POST", submit, CODE, owner);
        call(400, "POST", submit, Map.of("language", "java", "sourceCode", "demo"), learner);
        var first = call(201, "POST", submit, CODE, learner);
        assertTrue(first.get("late").asBoolean());
        assertEquals(1, first.get("attemptNumber").asInt());
        call(409, "POST", submit, CODE, learner);
        jdbc.update("update submissions set status='FAILED' where id=?", first.get("id").asLong());
        assertEquals(2, call(201, "POST", submit, CODE, learner).get("attemptNumber").asInt());
        call(409, "DELETE", path, null, owner);
        input.put("maxAttempts", 5);
        call(409, "PUT", path, input, owner);
        call(204, "POST", path + "/close", null, owner);
        call(409, "POST", submit, CODE, learner);
        assertEquals(0, call(200, "GET", "/submissions", null, null).get("totalElements").asInt());
    }

    @Test
    void localProblemNeverContributesToPublicStatsEvenInPublicClassroom() throws Exception {
        String path = create(payload());
        call(204, "POST", path + "/publish", null, owner);
        var result = call(201, "POST", path + "/problems/" + privateId + "/submissions", CODE, learner);
        long id = result.get("id").asLong();
        jdbc.update("update submissions set status='COMPLETED', verdict='AC' where id=?", id);
        assertEquals(0, submissions.countByUserId(learnerId));
        assertEquals(0, submissions.countAcceptedByUserId(learnerId));
        assertEquals(0, submissions.countSolvedProblemsByUserId(learnerId));
        assertTrue(submissions.findProblemSubmissionStats(List.of(privateId)).isEmpty());
        assertEquals(0, call(200, "GET", "/problems/me/solved", null, learner).get("totalElements").asInt());
        assertEquals(0, call(200, "GET", "/submissions", null, null).get("totalElements").asInt());
        call(200, "GET", classroom + "/submissions/" + id, null, learner);
    }

    @Test
    void extendingDeadlineAfterSubmissionsRequiresExplicitReopen() throws Exception {
        var input = payload();
        var path = create(input);
        call(204, "POST", path + "/publish", null, owner);
        var submit = path + "/problems/" + publicId + "/submissions";
        call(201, "POST", submit, CODE, learner);

        input.put("dueAt", Instant.now().minusSeconds(60).toString());
        assertEquals("CLOSED", call(200, "PUT", path, input, owner).get("status").asString());
        input.put("allowLate", true);
        assertEquals("CODE_ASSIGNMENT_HAS_SUBMISSIONS",
                call(409, "PUT", path, input, owner).get("message").asString());
        call(409, "POST", submit, CODE, learner);

        input.put("allowLate", false);
        input.put("dueAt", Instant.now().plusSeconds(3600).toString());
        assertEquals("CLOSED", call(200, "PUT", path, input, owner).get("status").asString());
        call(409, "POST", submit, CODE, learner);
        call(204, "POST", path + "/reopen", null, owner);
        call(201, "POST", submit, CODE, learner);
    }

    @Test
    void locksLatePolicyAndClosingInstantAfterFirstSubmission() throws Exception {
        var input = payload();
        var end = Instant.ofEpochSecond(Instant.now().getEpochSecond() + 3600);
        input.put("dueAt", end.minusSeconds(1800).toString());
        input.put("allowLate", true);
        input.put("closesAt", end.toString());
        var path = create(input);
        call(204, "POST", path + "/publish", null, owner);
        call(201, "POST", path + "/problems/" + publicId + "/submissions", CODE, learner);

        input.put("closesAt", end.plusSeconds(600).toString());
        call(409, "PUT", path, input, owner);
        input.remove("closesAt");
        call(409, "PUT", path, input, owner);
        input.put("closesAt", end.atOffset(java.time.ZoneOffset.ofHours(7)).toString());
        input.put("title", "Updated title");
        call(200, "PUT", path, input, owner);
    }

    private List<HttpResponse<String>> submitTogether(int maxAttempts) throws Exception {
        var input = payload();
        input.put("maxAttempts", maxAttempts);
        var path = create(input);
        call(204, "POST", path + "/publish", null, owner);
        var endpoint = "/api" + path + "/problems/" + publicId + "/submissions";
        var start = new CyclicBarrier(2);
        Callable<HttpResponse<String>> submit = () -> {
            start.await(5, TimeUnit.SECONDS);
            return send("POST", endpoint, CODE, learner);
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(submit);
            var second = pool.submit(submit);
            return List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
        }
    }

    @Test
    void concurrentSubmissionsReserveDistinctNumbers() throws Exception {
        var numbers = new ArrayList<Integer>();
        for (var response : submitTogether(2)) {
            assertEquals(201, response.statusCode(), response.body());
            numbers.add(mapper.readTree(response.body()).get("attemptNumber").asInt());
        }
        assertEquals(List.of(1, 2), numbers.stream().sorted().toList());
        assertEquals(2, submissions.count());
    }

    @Test
    void concurrentSubmissionsCannotBothTakeTheLastAttempt() throws Exception {
        var results = submitTogether(1);
        assertEquals(List.of(201, 409), results.stream().map(HttpResponse::statusCode).sorted().toList());
        var rejected = results.stream().filter(r -> r.statusCode() == 409).findFirst().orElseThrow();
        assertEquals("CODE_ASSIGNMENT_ATTEMPTS_EXHAUSTED", mapper.readTree(rejected.body()).get("message").asString());
        assertEquals(1, submissions.count());
    }

    private String token(String username, String role) {
        jdbc.update("insert into users(username, email, password_hash, role, enabled, must_change_password, token_version, created_at, updated_at) values (?, ?, ?, ?, true, false, 0, current_timestamp, current_timestamp)",
                username, username + "@example.com", "test-only", role);
        Long id = jdbc.queryForObject("select id from users where username=?", Long.class, username);
        Instant now = Instant.now();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder().subject(id.toString()).issuedAt(now).expiresAt(now.plusSeconds(600))
                        .claim("token_version", 0).build())).getTokenValue();
    }

    private HttpResponse<String> send(String method, String path, Object body, String token) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json");
        if (token != null) builder.header("Authorization", "Bearer " + token);
        builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
}
