package com.codeforge.backend.classroom;

import java.net.URI;
import java.net.http.*;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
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
        properties = "spring.datasource.url=jdbc:h2:mem:classroom;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
// Replace the Hibernate-generated tables in this isolated H2 database with the actual V27 schema.
@Sql(statements = {"drop table classroom_audit_logs", "drop table classroom_join_requests",
        "drop table classroom_invites", "drop table classroom_members", "drop table classrooms"},
        executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
@Sql(scripts = "/db/migration/V27__create_classrooms.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class ClassroomApiTests {
    @LocalServerPort private int port;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtEncoder encoder;
    @Autowired private ObjectMapper mapper;
    private final HttpClient client = HttpClient.newHttpClient();
    private static final String ROOT = "/api/classrooms";
    private String owner, student, manager, admin;
    private long studentId;

    @BeforeEach
    void setup() {
        for (String table : List.of("classroom_audit_logs", "classroom_join_requests", "classroom_invites",
                "classroom_members", "classrooms", "users")) {
            jdbc.update("delete from " + table);
        }
        owner = token("owner", "USER");
        student = token("student", "USER");
        manager = token("manager", "PROBLEM_MANAGER");
        admin = token("admin", "ADMIN");
        studentId = jdbc.queryForObject("select id from users where username='student'", Long.class);
    }

    private JsonNode call(int status, String method, String path, Object body, String token) throws Exception {
        var response = send(method, ROOT + path, body, token);
        assertEquals(status, response.statusCode(), method + " " + path + " " + response.body());
        return response.body().isBlank() ? null : mapper.readTree(response.body());
    }

    private String create(String policy, int capacity) throws Exception {
        return "/" + call(201, "POST", "", Map.of("name", "Java", "visibility", "PUBLIC",
                "joinPolicy", policy, "capacity", capacity), owner).get("id").asLong();
    }

    @Test
    void inviteByEmailIsBoundToTheRegisteredAccount() throws Exception {
        String path = create("INVITE_ONLY", 10) + "/invites";
        var email = Map.of("targetEmail", " Student@Example.COM ", "maxUses", 9);
        call(400, "POST", path, Map.of("targetEmail", " "), owner);
        call(400, "POST", path, Map.of("targetEmail", "invalid"), owner);
        call(400, "POST", path, Map.of("targetEmail", "student@example.com", "targetUserId", studentId), owner);
        call(404, "POST", path, Map.of("targetEmail", "unknown@example.com"), owner);
        assertEquals(0, call(200, "GET", path, null, owner).get("totalElements").asInt());

        var invite = call(201, "POST", path, email, owner);
        assertEquals(studentId, invite.get("targetUserId").asLong());
        assertEquals(1, invite.get("maxUses").asInt());
        assertFalse(invite.has("targetEmail"));
        assertEquals(invite.get("id"), call(200, "GET", "/me/invites", null, student).at("/content/0/id"));
        var code = Map.of("code", invite.get("code").asString());
        call(403, "POST", "/join-by-code", code, manager);
        call(200, "POST", "/join-by-code", code, student);
        call(403, "POST", path, email, student);
    }

    @Test
    void privateInvitationAndOwnership() throws Exception {
        call(401, "GET", "/me", null, null);
        call(400, "POST", "", Map.of("name", " "), owner);
        var room = call(201, "POST", "", Map.of("name", "Private"), owner);
        String path = "/" + room.get("id").asLong();
        assertEquals("PRIVATE", room.get("visibility").asString());
        assertEquals(0, call(200, "GET", "", null, null).get("content").size());
        call(404, "GET", path, null, manager);
        call(403, "POST", path+"/join", null, student);
        call(403, "POST", path+"/leave", null, owner);
        var invite = call(201, "POST", path+"/invites", Map.of("targetUserId", studentId), owner);
        var code = Map.of("code", invite.get("code").asString());
        call(403, "POST", "/join-by-code", code, manager);
        assertEquals(1, call(200, "GET", "/me/invites", null, student).get("content").size());
        call(200, "GET", path, null, student);
        call(200, "POST", "/join-by-code", code, student);
        assertEquals("STUDENT", call(200, "GET", path, null, student).get("myRole").asString());
        call(403, "POST", path+"/invites", Map.of(), student);
        call(204, "POST", path+"/transfer-ownership", Map.of("userId", studentId), owner);
        call(403, "DELETE", path, null, owner);
        call(403, "POST", path+"/leave", null, student);
        call(200, "GET", path+"/audit-logs", null, student);
        call(204, "DELETE", path, null, student);
        call(404, "GET", path, null, student);
    }

    @Test
    void approvalIsScopedAndBansSurviveNewInvites() throws Exception {
        String path = create("APPROVAL_REQUIRED", 2);
        String other = create("OPEN", 2);
        call(200, "GET", path, null, null);
        call(200, "POST", path+"/join", null, student);
        assertTrue(call(200, "GET", path, null, student).get("joinPending").asBoolean());
        assertFalse(call(200, "GET", path, null, manager).get("joinPending").asBoolean());
        call(409, "POST", path+"/join", null, student);
        String requests = "/join-requests";
        long key = call(200, "GET", path+requests, null, owner).get("content").get(0).get("id").asLong();
        String approve = requests+"/"+key+"/approve";
        call(404, "POST", other+approve, null, owner);
        call(403, "POST", path+approve, null, manager);
        call(204, "POST", path+approve, null, owner);
        assertFalse(call(200, "GET", path, null, student).get("joinPending").asBoolean());
        String member = path+"/members/"+studentId;
        call(204, "POST", member+"/ban", null, owner);
        call(403, "GET", path+"/members", null, student);
        var invite = call(201, "POST", path+"/invites", Map.of("maxUses", 1), owner);
        var code = Map.of("code", invite.get("code").asString());
        call(403, "POST", "/join-by-code", code, student);
        call(204, "POST", member+"/unban", null, owner);
        call(403, "GET", path+"/members", null, student);
        call(200, "POST", "/join-by-code", code, student);
        assertEquals("STUDENT", call(200, "GET", path, null, student).get("myRole").asString());
        call(204, "POST", path+"/leave", null, student);
        assertEquals("CODE_CLASSROOM_INVITE_EXHAUSTED",
                call(403, "POST", "/join-by-code", code, manager).get("message").asString());
    }

    @Test
    void moderationAndTeacherBoundaries() throws Exception {
        String path = create("OPEN", 3);
        call(200, "POST", path+"/join", null, student);
        String role = path+"/members/"+studentId+"/role";
        call(403, "PATCH", role, Map.of("role", "TEACHER"), student);
        call(204, "PATCH", role, Map.of("role", "TEACHER"), owner);
        call(403, "PUT", path, Map.of("name", "Java", "capacity", 9), student);
        call(200, "PUT", path, Map.of("name", "Java II"), student);
        call(403, "POST", path+"/suspend", null, owner);
        call(204, "POST", path+"/suspend", null, admin);
        call(403, "POST", path+"/restore", null, owner);
        call(204, "POST", path+"/unsuspend", null, admin);
        call(204, "POST", path+"/archive", null, owner);
        call(409, "POST", path+"/join", null, manager);
        call(200, "GET", path+"/members", null, student);
        call(204, "POST", path+"/restore", null, owner);
        call(200, "POST", path+"/join", null, manager);
    }

    @Test
    void simultaneousAdmissionsCannotExceedCapacity() throws Exception {
        String path = create("OPEN", 2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> send("POST", ROOT+path+"/join", null, student).statusCode());
            var b = pool.submit(() -> send("POST", ROOT+path+"/join", null, manager).statusCode());
            assertEquals(List.of(200, 409), List.of(a.get(), b.get()).stream().sorted().toList());
        }
        assertEquals(2, call(200, "GET", path+"/members", null, owner).get("content").size());
    }

    @Test
    void privateClassRequiresProofOfInvitationEvenWhenIdIsKnown() throws Exception {
        var room = call(201, "POST", "", Map.of("name", "Private", "joinPolicy", "OPEN"), owner);
        String path = "/" + room.get("id").asLong();
        call(403, "POST", path+"/join", null, student);
        var invite = call(201, "POST", path+"/invites", Map.of(), owner);
        var code = Map.of("code", invite.get("code").asString());
        call(200, "POST", "/preview-by-code", code, student);
        call(403, "GET", path+"/members", null, student);
        call(204, "DELETE", path+"/invites/"+invite.get("id").asLong(), null, owner);
        assertEquals("CODE_CLASSROOM_INVITE_REVOKED",
                call(403, "POST", "/preview-by-code", code, student).get("message").asString());
        call(403, "POST", "/join-by-code", code, student);
    }

    @Test
    void rejectionAllowsNewRequestAndAssistantCannotManageStudents() throws Exception {
        String path = create("APPROVAL_REQUIRED", 3);
        call(200, "POST", path+"/join", null, student);
        String requests = path+"/join-requests";
        long key = call(200, "GET", requests, null, owner).get("content").get(0).get("id").asLong();
        call(204, "POST", requests+"/"+key+"/reject", null, owner);
        call(200, "POST", path+"/join", null, student);
        key = call(200, "GET", requests, null, owner).get("content").get(0).get("id").asLong();
        call(204, "POST", requests+"/"+key+"/approve", null, owner);
        String member = path+"/members/"+studentId;
        call(204, "PATCH", member+"/role", Map.of("role", "ASSISTANT"), owner);
        call(403, "GET", requests, null, student);
        call(403, "POST", path+"/invites", Map.of(), student);
        call(204, "DELETE", member, null, owner);
        call(403, "GET", path+"/members", null, student);
        call(200, "POST", path+"/join", null, student);
    }

    @Test
    void simultaneousRedemptionsRespectSingleUseInvite() throws Exception {
        String path = create("INVITE_ONLY", 3);
        var invite = call(201, "POST", path + "/invites", Map.of("maxUses", 1), owner);
        var code = Map.of("code", invite.get("code").asString());
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> send("POST", ROOT + "/join-by-code", code, student).statusCode());
            var b = pool.submit(() -> send("POST", ROOT + "/join-by-code", code, manager).statusCode());
            assertEquals(List.of(200, 403), List.of(a.get(), b.get()).stream().sorted().toList());
        }
        assertEquals(2, call(200, "GET", path + "/members", null, owner).get("content").size());
        assertEquals(1, call(200, "GET", path + "/invites", null, owner).get("content").get(0).get("uses").asInt());
        assertEquals(1, call(200, "GET", "/me", null, owner).get("content").size());
    }

    private void assertTwoPages(String path, String token, String key) throws Exception {
        var first = call(200, "GET", path + "?size=1", null, token);
        var second = call(200, "GET", path + "?size=1&page=1", null, token);
        assertEquals(2, first.get("totalElements").asInt(), path);
        assertEquals(2, first.get("totalPages").asInt(), path);
        assertEquals(1, second.get("number").asInt(), path);
        assertEquals(1, first.get("content").size(), path);
        assertEquals(1, second.get("content").size(), path);
        assertNotEquals(first.get("content").get(0).get(key), second.get("content").get(0).get(key), path);
    }

    @Test
    void paginatesAllClassroomListsAndCountsOnlyVisibleRows() throws Exception {
        String open = create("OPEN", 3);
        String approval = create("APPROVAL_REQUIRED", 3);
        call(201, "POST", "", Map.of("name", "Private"), manager);
        assertTwoPages("", null, "id");
        assertTwoPages("/me", owner, "id");
        call(200, "POST", open + "/join", null, manager);
        assertTwoPages(open + "/members", manager, "userId");
        assertTwoPages(open + "/audit-logs", owner, "id");
        for (String applicant : List.of(student, manager)) {
            call(200, "POST", approval + "/join", null, applicant);
        }
        assertTwoPages(approval + "/join-requests", owner, "id");
        var target = Map.of("targetUserId", studentId);
        call(201, "POST", open + "/invites", target, owner);
        call(201, "POST", open + "/invites", target, owner);
        assertTwoPages(open + "/invites", owner, "id");
        var expired = call(201, "POST", approval + "/invites", target, owner);
        jdbc.update("update classroom_invites set expires_at = current_timestamp where id = ?",
                expired.get("id").asLong());
        assertEquals("CODE_CLASSROOM_INVITE_EXPIRED", call(403, "POST", "/preview-by-code",
                Map.of("code", expired.get("code").asString()), student).get("message").asString());
        var used = call(201, "POST", approval + "/invites", target, owner);
        call(200, "POST", "/join-by-code", Map.of("code", used.get("code").asString()), student);
        assertTwoPages("/me/invites", student, "id");
    }

    @Test
    void validatesPaginationAndKeepsTotalsBeyondLastPage() throws Exception {
        create("OPEN", 2);
        for (String query : List.of("page=-1", "page=x", "size=0", "size=101", "size=x")) {
            call(400, "GET", "?" + query, null, null);
        }
        var page = call(200, "GET", "?page=1", null, null);
        assertEquals(20, page.get("size").asInt());
        assertEquals(1, page.get("totalElements").asInt());
        assertEquals(0, page.get("content").size());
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
