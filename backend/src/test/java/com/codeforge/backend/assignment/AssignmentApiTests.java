package com.codeforge.backend.assignment;

import com.codeforge.backend.judge.service.JudgeService;
import com.codeforge.backend.judge.dto.RunCodeResult;
import static org.mockito.Mockito.*;
import com.codeforge.backend.problem.enums.ProblemStatus;
import com.codeforge.backend.problem.model.Problem;
import com.codeforge.backend.problem.repository.ProblemRepository;
import com.codeforge.backend.testcase.model.TestCase;
import com.codeforge.backend.testcase.repository.TestCaseRepository;
import com.codeforge.backend.user.repository.UserRepository;
import com.codeforge.backend.submission.repository.SubmissionRepository;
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
@Sql(statements = {"alter table submissions drop column submission_context",
        "alter table submissions drop column assignment_problem_id",
        "alter table submissions drop column late", "alter table submissions drop column attempt_number"},
        executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
@Sql(scripts = {"/db/migration/V30__assignment_submissions.sql", "/db/migration/V31__submission_context.sql"}, executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class AssignmentApiTests {
    @MockitoBean private JudgeService runner;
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
    void publishChecksFinalDeadlineAndReportsServerTime() throws Exception {
        var now = java.time.OffsetDateTime.now();
        var input = payload();
        input.put("dueAt", now.minusMinutes(5).toString());
        var path = create(input);
        assertEquals("CODE_ASSIGNMENT_ALREADY_EXPIRED",
                call(409, "POST", path + "/publish", null, owner).get("message").asString());
        assertEquals("DRAFT", call(200, "GET", path, null, owner).get("status").asString());
        input.put("allowLate", true);
        input.put("closesAt", now.plusMinutes(5).toString());
        call(200, "PUT", path, input, owner);
        call(204, "POST", path + "/publish", null, owner);
        var detail = call(200, "GET", path, null, learner);
        assertEquals("LATE", detail.get("status").asString());
        assertFalse(java.time.OffsetDateTime.parse(detail.get("serverTime").asString()).isBefore(now));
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
    void invitedStudentCannotCreateAssignmentInPrivateClassroom() throws Exception {
        var room = call(201, "POST", "/classrooms", Map.of("name", "Private class",
                "visibility", "PRIVATE", "joinPolicy", "INVITE_ONLY"), owner);
        String path = "/classrooms/" + room.get("id").asLong();
        var invite = call(201, "POST", path + "/invites", Map.of("targetUserId", learnerId), owner);
        call(200, "POST", "/classrooms/join-by-code", Map.of("code", invite.get("code").asString()), learner);
        var body = Map.of("title", "Week 1", "problems", List.of(Map.of("problemId", publicId, "points", 100)));
        call(403, "POST", path + "/assignments", body, learner);
        call(201, "POST", path + "/assignments", body, owner);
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
    void rejudgeUsesClassroomPermissionsAndPreservesFreeAttempt() throws Exception {
        String path = create(payload());
        call(204, "POST", path + "/publish", null, owner);
        var result = call(201, "POST", path + "/problems/" + publicId + "/submissions", CODE, learner);
        long id = result.get("id").asLong();
        String endpoint = classroom + "/submissions/" + id + "/rejudge";
        jdbc.update("update submissions set status='FAILED' where id=?", id);
        call(403, "POST", endpoint, null, learner);
        call(403, "POST", endpoint, null, other);
        call(404, "POST", "/submissions/" + id + "/rejudge", null, other);
        call(204, "POST", endpoint, null, owner);
        call(409, "POST", endpoint, null, owner);
        jdbc.update("update submissions set status='COMPLETED', verdict='AC' where id=?", id);
        var grade = call(200, "GET", path + "/progress/me", null, learner);
        assertEquals(0, grade.at("/problems/0/usedAttempts").asInt());
        assertEquals(0, submissions.usedAttempts(result.get("assignmentProblemId").asLong(), learnerId));
        call(204, "PATCH", classroom + "/members/" + otherId + "/role", Map.of("role", "TEACHER"), owner);
        String bulk = classroom + "/submissions/rejudge";
        var scope = Map.of("assignmentId", Long.parseLong(path.substring(path.lastIndexOf('/') + 1)));
        call(403, "POST", bulk, scope, learner);
        call(404, "POST", "/submissions/rejudge", Map.of("ids", java.util.List.of(id)), other);
        assertEquals(1, call(200, "POST", bulk, scope, other).get("queued").asInt());
        assertEquals(0, submissions.usedAttempts(result.get("assignmentProblemId").asLong(), learnerId));
        jdbc.update("update submissions set status='COMPLETED', verdict='AC' where id=?", id);
        call(204, "POST", endpoint, null, other);
        assertEquals(1, submissions.count());
    }

    @Test
    void classAcForSharedProblemCountsInStatsAndPersonalHistoryOnly() throws Exception {
        String path = create(payload());
        call(204, "POST", path + "/publish", null, owner);
        String history = classroom + "/submissions";
        var result = call(201, "POST", path + "/problems/" + publicId + "/submissions", CODE, learner);
        long id = result.get("id").asLong();
        assertEquals("ASSIGNMENT", jdbc.queryForObject(
                "select submission_context from submissions where id=?", String.class, id));
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class, () ->
                jdbc.update("update submissions set submission_context='PRACTICE' where id=?", id));
        assertEquals("PENDING", result.get("status").asString());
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
        String run = path + "/problems/" + privateId + "/run";
        call(404, "POST", run, CODE, learner);
        call(404, "POST", submit, CODE, learner);
        call(204, "POST", path + "/publish", null, owner);
        call(404, "POST", submit, CODE, other);
        call(403, "POST", submit, CODE, owner);
        call(400, "POST", submit, Map.of("language", "java", "sourceCode", "demo"), learner);
        call(404, "POST", run, CODE, other);
        call(403, "POST", run, CODE, owner);
        call(400, "POST", run, Map.of("language", "java", "sourceCode", "demo"), learner);
        var custom = Map.of("language", "cpp", "sourceCode", "int main(){}", "input", "42");
        when(runner.run(eq("cpp"), eq("int main(){}"), eq("42"), anyInt(), anyInt()))
                .thenReturn(new RunCodeResult(0, "ok", 0, 1, 128, null));
        assertEquals("ok", call(200, "POST", run, custom, learner).get("stdout").asString());
        var first = call(201, "POST", submit, CODE, learner);
        assertTrue(first.get("late").asBoolean());
        assertEquals(1, first.get("attemptNumber").asInt());
        call(409, "POST", submit, CODE, learner);
        call(200, "POST", run, custom, learner);
        jdbc.update("update submissions set status='FAILED' where id=?", first.get("id").asLong());
        assertEquals(2, call(201, "POST", submit, CODE, learner).get("attemptNumber").asInt());
        call(409, "DELETE", path, null, owner);
        input.put("maxAttempts", 5);
        call(409, "PUT", path, input, owner);
        call(204, "POST", path + "/close", null, owner);
        call(409, "POST", run, CODE, learner);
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
    void reopenExpiredWindowKeepsLatePolicyAndAttempts() throws Exception {
        for (boolean late : List.of(false, true)) {
            var input = payload();
            input.put("allowLate", late);
            input.put("dueAt", Instant.now().plusSeconds(120).toString());
            input.put("maxAttempts", 1);
            if (late) input.put("closesAt", Instant.now().plusSeconds(240).toString());
            var path = create(input);
            call(204, "POST", path + "/publish", null, owner);
            var submit = path + "/problems/" + publicId + "/submissions";
            call(201, "POST", submit, CODE, learner);
            jdbc.update("update assignments set due_at=?, closes_at=? where id=?",
                    java.time.OffsetDateTime.now().minusSeconds(120), late ? java.time.OffsetDateTime.now().minusSeconds(60) : null,
                    Long.parseLong(path.substring(path.lastIndexOf('/') + 1)));
            var reopen = path + "/reopen";
            call(409, "POST", reopen, null, owner);
            call(400, "POST", reopen, Map.of("deadline", Instant.now().minusSeconds(10).toString()), owner);
            var extension = Map.of("deadline", Instant.now().plusSeconds(3600).toString());
            call(403, "POST", reopen, extension, learner);
            call(204, "POST", reopen, extension, owner);
            assertEquals(late ? "LATE" : "OPEN", call(200, "GET", path, null, learner).get("status").asString());
            call(409, "POST", submit, CODE, learner);
        }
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
        assertEquals(List.of(201, 409), results.stream().map(response -> response.statusCode()).sorted().toList());
        var rejected = results.stream().filter(r -> r.statusCode() == 409).findFirst().orElseThrow();
        assertEquals("CODE_ASSIGNMENT_ATTEMPTS_EXHAUSTED", mapper.readTree(rejected.body()).get("message").asString());
        assertEquals(1, submissions.count());
    }

    private String publish(Map<String, Object> input) throws Exception {
        var path = create(input);
        call(204, "POST", path + "/publish", null, owner);
        return path;
    }

    private long submit(String path, long problemId, String token, String verdict) throws Exception {
        var result = call(201, "POST", path + "/problems/" + problemId + "/submissions", CODE, token);
        long id = result.get("id").asLong();
        if (verdict != null) {
            jdbc.update("update submissions set status='COMPLETED', verdict=? where id=?", verdict, id);
        }
        return id;
    }

    @Test
    void gradesBestResultOnceAndReflectsRejudgingWithoutMixingAssignments() throws Exception {
        var path = publish(payload());
        var second = publish(payload());
        submit(second, publicId, learner, "AC");
        var practice = new HashMap<String, Object>(CODE);
        practice.put("problemId", publicId);
        long free = call(201, "POST", "/submissions", practice, learner).get("id").asLong();
        jdbc.update("update submissions set status='COMPLETED', verdict='AC' where id=?", free);
        long first = submit(path, privateId, learner, "AC");
        long repeated = submit(path, privateId, learner, "AC");
        submit(path, privateId, learner, "WA");
        var grade = call(200, "GET", path + "/progress/me", null, learner);
        assertEquals(60, grade.get("points").asInt());
        assertEquals(100, grade.get("maxPoints").asInt());
        assertEquals(1, grade.get("solved").asInt());
        assertEquals("ACCEPTED", grade.at("/problems/0/status").asString());
        assertEquals("NOT_SUBMITTED", grade.at("/problems/1/status").asString());
        var stats = call(200, "GET", path + "/statistics", null, owner);
        assertEquals(2, stats.get("students").asInt());
        assertEquals(1, stats.get("notSubmitted").asInt());
        assertEquals(30, stats.get("averagePoints").asInt());
        assertEquals(66.67, stats.at("/problems/0/acceptanceRate").asDouble(), 0.001);
        assertTrue(stats.at("/problems/1/acceptanceRate").isNull());
        var page = call(200, "GET", path + "/grades?size=1", null, owner);
        assertEquals(2, page.get("totalElements").asInt());
        assertEquals(60, page.at("/content/0/points").asInt());
        var csv = send("GET", "/api" + path + "/grades.csv", null, owner);
        assertEquals(200, csv.statusCode(), csv.body());
        assertTrue(csv.body().contains("\"learner\",60,100,1,2,3,60,0"));
        jdbc.update("update submissions set verdict='WA' where id in (?, ?)", first, repeated);
        grade = call(200, "GET", path + "/progress/me", null, learner);
        assertEquals(0, grade.get("points").asInt());
        assertEquals("ATTEMPTED", grade.at("/problems/0/status").asString());
    }

    @Test
    void distinguishesLatePendingAndSystemFailures() throws Exception {
        var input = payload();
        input.put("dueAt", Instant.now().minusSeconds(30).toString());
        input.put("allowLate", true);
        var path = publish(input);
        submit(path, privateId, learner, null);
        submit(path, publicId, learner, "SE");
        var progress = call(200, "GET", path + "/progress/me", null, learner);
        assertEquals("JUDGING", progress.at("/problems/0/status").asString());
        assertEquals("SYSTEM_ERROR", progress.at("/problems/1/status").asString());
        assertEquals(0, progress.at("/problems/1/usedAttempts").asInt());
        submit(path, privateId, learner, "AC");
        submit(path, publicId, learner, "AC");
        progress = call(200, "GET", path + "/progress/me", null, learner);
        assertTrue(progress.get("completed").asBoolean());
        assertTrue(progress.at("/problems/0/acceptedLate").asBoolean());
        assertEquals(100, progress.get("points").asInt());
        var stats = call(200, "GET", path + "/statistics", null, owner);
        assertEquals(1, stats.get("completed").asInt());
        assertEquals(2, stats.at("/problems/0/lateSubmissions").asInt());
        assertEquals(100, stats.at("/problems/1/acceptanceRate").asInt());
    }

    @Test
    void classroomGradesUseOnlyStartedAndAssignedWork() throws Exception {
        create(payload());
        var input = payload();
        input.put("opensAt", Instant.now().plusSeconds(3600).toString());
        var future = publish(input);
        call(404, "GET", future + "/progress/me", null, learner);
        var all = publish(payload());
        input.remove("opensAt");
        input.put("audience", "SELECTED_MEMBERS");
        input.put("recipientIds", List.of(learnerId));
        var selected = publish(input);
        submit(selected, privateId, learner, "AC");
        submit(selected, publicId, learner, "AC");
        submit(all, publicId, other, "WA");
        var stats = call(200, "GET", classroom + "/statistics", null, owner);
        assertEquals(2, stats.get("assignments").asInt());
        assertEquals(3, stats.get("assigned").asInt());
        assertEquals(1, stats.get("completed").asInt());
        assertEquals(1, stats.get("notSubmitted").asInt());
        assertEquals(33.33, stats.get("completionRate").asDouble(), 0.001);
        var rows = call(200, "GET", classroom + "/grades", null, owner);
        assertEquals(200, rows.at("/content/0/maxPoints").asInt());
        assertEquals(100, rows.at("/content/1/maxPoints").asInt());
        assertEquals(1, call(200, "GET", selected + "/grades?size=1", null, owner).get("totalElements").asInt());
        call(404, "GET", selected + "/progress/me", null, other);
        call(403, "GET", classroom + "/statistics", null, other);
        call(403, "GET", classroom + "/grades", null, learner);
        call(403, "GET", all + "/grades", null, learner);
        call(403, "GET", all + "/statistics", null, learner);
        assertEquals(403, send("GET", "/api" + all + "/grades.csv", null, learner).statusCode());
        call(400, "GET", all + "/grades?size=101", null, owner);
        call(204, "PATCH", classroom + "/members/" + otherId + "/role", Map.of("role", "ASSISTANT"), owner);
        assertEquals(1, call(200, "GET", all + "/grades", null, other).get("totalElements").asInt());
        call(204, "POST", classroom + "/leave", null, learner);
        call(403, "GET", all + "/progress/me", null, learner);
        assertEquals(0, call(200, "GET", all + "/statistics", null, owner).get("students").asInt());
    }

    @Test
    void leaderboardRespectsDeadlineAudienceAndTiesAcrossPages() throws Exception {
        var path = publish(payload());
        var board = path + "/leaderboard";
        call(403, "GET", board, null, learner);
        call(200, "PUT", classroom, Map.of("name", "Algorithms", "leaderboard", "AFTER_DEADLINE"), owner);
        call(403, "GET", board, null, learner);
        var input = payload();
        input.put("allowLate", true);
        input.put("dueAt", Instant.now().minusSeconds(60).toString());
        var late = publish(input);
        call(200, "GET", late + "/leaderboard", null, learner);
        call(200, "PUT", classroom, Map.of("name", "Algorithms", "leaderboard", "ALWAYS"), owner);
        assertEquals(1, call(200, "GET", path + "/grades?page=1&size=1", null, owner)
                .at("/content/0/rank").asInt());
        var tied = call(200, "GET", board + "?page=1&size=1", null, learner);
        assertEquals(1, tied.at("/content/0/rank").asInt());
        submit(path, publicId, other, "AC");
        var ranked = call(200, "GET", board, null, learner);
        assertEquals(otherId, ranked.at("/content/0/userId").asLong());
        assertEquals(2, ranked.at("/content/1/rank").asInt());
        var grades = call(200, "GET", path + "/grades", null, owner);
        assertEquals(otherId, grades.at("/content/0/userId").asLong());
        assertEquals("ACCEPTED", grades.at("/content/0/problems/1/status").asString());
        assertEquals(2, grades.at("/content/1/rank").asInt());
        assertFalse(ranked.at("/content/0").has("problems"));
        input.put("audience", "SELECTED_MEMBERS");
        input.put("recipientIds", List.of(learnerId));
        var restricted = publish(input);
        call(404, "GET", restricted + "/leaderboard", null, other);
        assertEquals(1, call(200, "GET", restricted + "/leaderboard", null, learner).get("totalElements").asInt());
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
