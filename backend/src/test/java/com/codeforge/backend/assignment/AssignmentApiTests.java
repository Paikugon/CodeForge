package com.codeforge.backend.assignment;

import com.codeforge.backend.problem.enums.ProblemStatus;
import com.codeforge.backend.problem.model.Problem;
import com.codeforge.backend.problem.repository.ProblemRepository;
import com.codeforge.backend.testcase.model.TestCase;
import com.codeforge.backend.testcase.repository.TestCaseRepository;
import com.codeforge.backend.user.repository.UserRepository;
import java.net.URI;
import java.net.http.*;
import java.time.Instant;
import java.util.*;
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
class AssignmentApiTests {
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
        for (String table : List.of("assignments", "classroom_audit_logs", "classroom_members",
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
        p.makePrivate();
        p.setStatus(ProblemStatus.READY);
        privateId = problems.saveAndFlush(p).getId();
        cases.saveAndFlush(new TestCase(privateId, "sample", "example", true, 0));
        cases.saveAndFlush(new TestCase(privateId, "hidden", "secret answer", false, 1));
        var shared = new Problem("Shared", "shared", "Public statement", 1000, 256);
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
        call(204, "PATCH", role, Map.of("role", "TEACHER"), owner);
        call(404, "POST", path + "/publish", null, other);
        call(404, "POST", list, payload(), other);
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
    void deletedClassroomsReleaseReferencesButArchivedOnesKeepThem() throws Exception {
        var path = create(payload());
        call(204, "POST", path + "/publish", null, owner);
        call(204, "POST", classroom + "/archive", null, owner);
        call(409, "POST", "/problems/" + privateId + "/reopen-draft", null, owner);
        call(204, "DELETE", classroom, null, owner);
        call(404, "GET", path, null, learner);
        call(204, "POST", "/problems/" + privateId + "/reopen-draft", null, owner);
        call(204, "DELETE", "/problems/" + publicId, null, other);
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
