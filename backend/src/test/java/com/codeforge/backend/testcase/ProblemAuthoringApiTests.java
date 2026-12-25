package com.codeforge.backend.testcase;

import com.codeforge.backend.judge.service.TestCaseStorageService;
import com.codeforge.backend.judge.service.JudgeService;
import com.codeforge.backend.judge.dto.RunCodeResult;
import com.codeforge.backend.problem.enums.ProblemStatus;
import com.codeforge.backend.problem.model.Problem;
import com.codeforge.backend.problem.service.ProblemAccessService;
import com.codeforge.backend.problem.service.ProblemService;
import com.codeforge.backend.problem.repository.ProblemRepository;
import com.codeforge.backend.testcase.repository.TestCaseRepository;
import com.codeforge.backend.testcase.service.TestCaseService;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.ArrayList;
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
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:codeforge-authoring-api;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class ProblemAuthoringApiTests {
    @LocalServerPort private int port;
    @Autowired private ProblemRepository problems;
    @Autowired private TestCaseRepository testCases;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtEncoder encoder;
    @Autowired private JwtDecoder decoder;
    @Autowired private ProblemAccessService problemAccess;
    @Autowired private ProblemService problemService;
    @Autowired private TestCaseService testCaseService;
    @Autowired private ObjectMapper mapper;
    @MockitoBean private JudgeService judge;
    @MockitoBean private TestCaseStorageService storageService;
    private final HttpClient client = HttpClient.newHttpClient();
    private String adminToken;
    private String problemManagerToken;
    private String memberToken;

    @BeforeEach
    void setUp() {
        for (String table : List.of("problem_tags", "submissions", "test_cases", "problems", "tags", "classroom_audit_logs", "classroom_members", "classrooms", "users")) {
            jdbc.update("delete from " + table);
        }
        adminToken = token("authoradmin", "ADMIN");
        problemManagerToken = token("problemmanager", "PROBLEM_MANAGER");
        memberToken = token("authormember", "USER");
        reset(storageService);
        when(storageService.getTestCaseDirectoryId(anyLong())).thenAnswer(call -> "codeforge_" + call.getArgument(0));
    }

    @Test
    void createsProblemAndNestedCasesAndOnlyExposesSamplesPublicly() throws Exception {
        var payload = problemPayload();
        payload.put("title", "  A plus B  ");
        payload.put("testCases", List.of(sample(), hidden()));
        var response = send("POST", "/api/problems", payload, adminToken);
        assertEquals(201, response.statusCode(), response.body());
        JsonNode body = mapper.readTree(response.body());
        long id = body.get("id").asLong();
        assertEquals("A plus B", body.get("title").asString());
        assertEquals("authoradmin", body.get("createdBy").asString());
        assertEquals(2, body.get("testCases").size());
        assertEquals(0, body.at("/testCases/0/orderIndex").asInt());
        assertEquals(1, body.at("/testCases/1/orderIndex").asInt());
        assertEquals(2, testCases.countByProblemId(id));
        verify(storageService, never()).getTestCaseDirectoryId(anyLong());

        assertEquals(204, send("POST", "/api/problems/" + id + "/submit-review", null, adminToken).statusCode());
        assertEquals(204, send("POST", "/api/problems/" + id + "/approve", null, problemManagerToken).statusCode());
        verify(storageService, times(1)).writeInfo(anyString(), anyMap(), eq(false));

        var publicResponse = send("GET", "/api/problems/" + id, null, null);
        assertEquals(200, publicResponse.statusCode());
        assertEquals(1, mapper.readTree(publicResponse.body()).get("testCases").size());
        assertFalse(publicResponse.body().contains("999 1"));
    }

    @Test
    void invalidNestedCaseLeavesNoProblemAndDoesNotSync() throws Exception {
        var payload = problemPayload();
        payload.put("testCases", List.of(sample(), Map.of("input", "invalid")));
        var response = send("POST", "/api/problems", payload, adminToken);
        assertEquals(400, response.statusCode());
        assertEquals("CODE_EXPECTED_OUTPUT_REQUIRED",
                mapper.readTree(response.body()).get("fieldErrors").get("testCases[1].expectedOutput").asString());
        assertEquals(0, problems.count());
        assertEquals(0, testCases.count());
        verify(storageService, never()).getTestCaseDirectoryId(anyLong());
    }

    @Test
    void serviceFailureRollsBackNewProblemAndEveryNestedCase() throws Exception {
        var payload = problemPayload();
        payload.put("testCases", List.of(
                Map.of("input", "1", "expectedOutput", "1", "orderIndex", Integer.MAX_VALUE), hidden()));
        var response = send("POST", "/api/problems", payload, adminToken);
        assertEquals(400, response.statusCode(), response.body());
        assertEquals("CODE_TEST_CASE_ORDER_EXHAUSTED", mapper.readTree(response.body()).get("message").asString());
        assertEquals(0, problems.count());
        assertEquals(0, testCases.count());
        verify(storageService, never()).getTestCaseDirectoryId(anyLong());
    }

    @Test
    void draftBatchAppendsIndexesWithoutSyncing() throws Exception {
        long id = problemId();
        assertEquals(201, send("POST", casesPath(id), sample(), adminToken).statusCode());
        clearInvocations(storageService);
        var response = send("POST", casesPath(id) + "/batch",
                Map.of("testCases", List.of(hidden(), sample())), adminToken);
        assertEquals(201, response.statusCode(), response.body());
        JsonNode body = mapper.readTree(response.body());
        assertEquals(1, body.get(0).get("orderIndex").asInt());
        assertEquals(2, body.get(1).get("orderIndex").asInt());
        assertEquals(3, testCases.countByProblemId(id));
        verifyNoInteractions(storageService);
    }

    @Test
    void explicitIndexesAreReservedAndEmptyInputOutputRemainValid() throws Exception {
        long id = problemId();
        var response = send("POST", casesPath(id) + "/batch", Map.of("testCases", List.of(
                Map.of("input", "", "expectedOutput", ""),
                Map.of("input", "1", "expectedOutput", "1", "orderIndex", 7))), adminToken);
        assertEquals(201, response.statusCode(), response.body());
        JsonNode body = mapper.readTree(response.body());
        assertEquals(8, body.get(0).get("orderIndex").asInt());
        assertEquals(7, body.get(1).get("orderIndex").asInt());
    }

    @Test
    void invalidBatchDoesNotPersistItsValidItems() throws Exception {
        long id = problemId();
        for (Object invalid : List.of(Map.of("input", "missing-output"),
                Map.of("input", "a", "expectedOutput", "b", "orderIndex", -1))) {
            var response = send("POST", casesPath(id) + "/batch",
                    Map.of("testCases", List.of(sample(), invalid)), adminToken);
            assertEquals(400, response.statusCode(), response.body());
        }
        var withNull = new ArrayList<Object>();
        withNull.add(sample());
        withNull.add(null);
        assertEquals(400, send("POST", casesPath(id) + "/batch",
                Map.of("testCases", withNull), adminToken).statusCode());
        assertEquals(0, testCases.countByProblemId(id));
        verify(storageService, never()).getTestCaseDirectoryId(anyLong());
    }

    @Test
    void rejectsMissingEmptyAndOversizedBatches() throws Exception {
        long id = problemId();
        for (Object payload : List.of(Map.of(), Map.of("testCases", List.of()),
                Map.of("testCases", java.util.Collections.nCopies(101, sample())))) {
            assertEquals(400, send("POST", casesPath(id) + "/batch", payload, adminToken).statusCode());
        }
        assertEquals(0, testCases.count());
        verify(storageService, never()).getTestCaseDirectoryId(anyLong());
    }

    @Test
    void mutationsRequireProblemManagementPermissionAndUnknownProblemReturns404() throws Exception {
        long id = problemId();
        var payload = Map.of("testCases", List.of(sample()));
        assertEquals(401, send("POST", casesPath(id) + "/batch", payload, null).statusCode());
        assertEquals(403, send("POST", casesPath(id) + "/batch", payload, memberToken).statusCode());
        assertEquals(404, send("POST", casesPath(Long.MAX_VALUE) + "/batch", payload, problemManagerToken).statusCode());
        assertEquals(0, testCases.count());
    }

    @Test
    void validatesProblemBoundsAndTagIdsBeforePersistence() throws Exception {
        for (var change : List.of(Map.entry("title", (Object) "   "), Map.entry("description", (Object) "\n\t"),
                Map.entry("timeLimitMs", (Object) 0), Map.entry("timeLimitMs", (Object) 30001),
                Map.entry("memoryLimitMb", (Object) 1025), Map.entry("difficulty", (Object) "IMPOSSIBLE"),
                Map.entry("slug", (Object) "Invalid Slug"), Map.entry("tagIds", (Object) List.of(-1)))) {
            var payload = problemPayload();
            payload.put(change.getKey(), change.getValue());
            assertEquals(400, send("POST", "/api/problems", payload, adminToken).statusCode(), change.toString());
        }
        var payload = problemPayload();
        payload.put("tagIds", List.of(Long.MAX_VALUE));
        assertEquals(404, send("POST", "/api/problems", payload, adminToken).statusCode());
        assertEquals(0, problems.count());
    }

    @Test
    void editingCasePreservesOmittedSampleFlagAndOrder() throws Exception {
        long id = problemId();
        var created = send("POST", casesPath(id), Map.of("input", "1", "expectedOutput", "1",
                "isSample", true, "orderIndex", 9), adminToken);
        long caseId = mapper.readTree(created.body()).get("id").asLong();
        var edited = send("PUT", casesPath(id) + "/" + caseId,
                Map.of("input", "2", "expectedOutput", "2"), adminToken);
        assertEquals(200, edited.statusCode());
        JsonNode body = mapper.readTree(edited.body());
        assertTrue(body.get("isSample").asBoolean());
        assertEquals(9, body.get("orderIndex").asInt());
    }

    @Test
    void problemEditRejectsNestedCasesWithoutChangingProblem() throws Exception {
        long id = problemId();
        var payload = problemPayload();
        payload.put("testCases", List.of(sample()));
        var response = send("PUT", "/api/problems/" + id, payload, adminToken);
        assertEquals(400, response.statusCode());
        assertEquals("CODE_TEST_CASES_CREATE_ONLY", mapper.readTree(response.body()).get("message").asString());
        assertEquals("Existing", problems.findById(id).orElseThrow().getTitle());
        assertEquals(0, testCases.count());
    }

    @Test
    void concurrentBatchesGetDifferentAutomaticIndexes() throws Exception {
        long id = problemId();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> send("POST", casesPath(id) + "/batch",
                    Map.of("testCases", List.of(sample(), hidden())), adminToken));
            var second = executor.submit(() -> send("POST", casesPath(id) + "/batch",
                    Map.of("testCases", List.of(sample(), hidden())), adminToken));
            assertEquals(201, first.get().statusCode());
            assertEquals(201, second.get().statusCode());
        }
        assertEquals(List.of(0, 1, 2, 3), testCases.findByProblemIdOrderByOrderIndexAscIdAsc(id)
                .stream().map(t -> t.getOrderIndex()).toList());
    }

    @Test
    void problemManagerCannotReviewTheirOwnProblem() throws Exception {
        var payload = problemPayload();
        payload.put("testCases", List.of(sample()));
        var created = send("POST", "/api/problems", payload, problemManagerToken);
        assertEquals(201, created.statusCode(), created.body());
        long id = mapper.readTree(created.body()).get("id").asLong();
        String path = "/api/problems/" + id;
        assertEquals(204, send("POST", path + "/submit-review", null, problemManagerToken).statusCode());

        var approve = send("POST", path + "/approve", null, problemManagerToken);
        assertEquals(403, approve.statusCode(), approve.body());
        assertTrue(approve.body().contains("CODE_PROBLEM_SELF_REVIEW_FORBIDDEN"));

        var reject = send("POST", path + "/reject", Map.of("reviewNote", "Needs changes"), problemManagerToken);
        assertEquals(403, reject.statusCode(), reject.body());
        assertTrue(reject.body().contains("CODE_PROBLEM_SELF_REVIEW_FORBIDDEN"));

        var pending = problems.findById(id).orElseThrow();
        assertEquals(ProblemStatus.PENDING_REVIEW, pending.getStatus());
        assertNull(pending.getReviewedBy());
        assertNull(pending.getReviewedAt());
        assertNull(pending.getReviewNote());
        verifyNoInteractions(storageService);
    }

    @Test
    void adminCanRejectAndApproveTheirOwnProblem() throws Exception {
        var payload = problemPayload();
        payload.put("testCases", List.of(sample()));
        var created = send("POST", "/api/problems", payload, adminToken);
        assertEquals(201, created.statusCode(), created.body());
        long id = mapper.readTree(created.body()).get("id").asLong();
        String path = "/api/problems/" + id;

        assertEquals(204, send("POST", path + "/submit-review", null, adminToken).statusCode());
        assertEquals(204, send("POST", path + "/reject", Map.of("reviewNote", "Needs changes"), adminToken).statusCode());
        assertEquals(ProblemStatus.REJECTED, problems.findById(id).orElseThrow().getStatus());

        assertEquals(204, send("POST", path + "/submit-review", null, adminToken).statusCode());
        assertEquals(204, send("POST", path + "/approve", null, adminToken).statusCode());
        var published = problems.findById(id).orElseThrow();
        assertEquals(ProblemStatus.PUBLISHED, published.getStatus());
        assertEquals(published.getCreatedBy().getId(), published.getReviewedBy().getId());
        assertTrue(published.isTestCasesSynced());
        verify(storageService).writeInfo(anyString(), anyMap(), eq(false));
    }

    @Test
    void adminCanPublishOnlyTheirOwnDraftDirectly() throws Exception {
        var payload = problemPayload();
        payload.put("testCases", List.of(sample()));
        var memberDraft = send("POST", "/api/problems", payload, memberToken);
        assertEquals(201, memberDraft.statusCode(), memberDraft.body());
        long memberId = mapper.readTree(memberDraft.body()).get("id").asLong();
        var blocked = send("POST", "/api/problems/" + memberId + "/approve", null, adminToken);
        assertEquals(409, blocked.statusCode(), blocked.body());
        assertEquals(ProblemStatus.DRAFT, problems.findById(memberId).orElseThrow().getStatus());
        verifyNoInteractions(storageService);

        payload.put("slug", "admin-draft");
        var adminDraft = send("POST", "/api/problems", payload, adminToken);
        assertEquals(201, adminDraft.statusCode(), adminDraft.body());
        long adminId = mapper.readTree(adminDraft.body()).get("id").asLong();
        String path = "/api/problems/" + adminId;
        assertEquals(409, send("POST", path + "/approve", null, problemManagerToken).statusCode());
        assertEquals(204, send("POST", path + "/approve", null, adminToken).statusCode());

        var published = problems.findById(adminId).orElseThrow();
        assertEquals(ProblemStatus.PUBLISHED, published.getStatus());
        assertEquals(published.getCreatedBy().getId(), published.getReviewedBy().getId());
        assertNotNull(published.getReviewedAt());
        assertTrue(published.isTestCasesSynced());
        verify(storageService).writeInfo(anyString(), anyMap(), eq(false));
    }

    @Test
    void missingReviewerReportsUserNotFound() {
        long id = problemId();
        var failure = assertThrows(ResponseStatusException.class, () -> problemService.approve(id, Long.MAX_VALUE, null));
        assertEquals(404, failure.getStatusCode().value());
        assertEquals("CODE_USER_NOT_FOUND", failure.getReason());
    }

    @Test
    void failedSyncLeavesReviewPendingAndApprovalCanBeRetried() throws Exception {
        var payload = problemPayload();
        payload.put("testCases", List.of(sample()));
        var created = send("POST", "/api/problems", payload, memberToken);
        assertEquals(201, created.statusCode(), created.body());
        long id = mapper.readTree(created.body()).get("id").asLong();
        String path = "/api/problems/" + id;
        assertEquals(204, send("POST", path + "/submit-review", null, memberToken).statusCode());

        doThrow(new IOException("Storage unavailable")).doNothing()
                .when(storageService).writeInfo(anyString(), anyMap(), eq(false));
        var failure = send("POST", path + "/approve", null, problemManagerToken);
        assertEquals(503, failure.statusCode(), failure.body());
        assertTrue(failure.body().contains("CODE_TEST_CASE_SYNC_FAILED"));
        var pending = problems.findById(id).orElseThrow();
        assertEquals(ProblemStatus.PENDING_REVIEW, pending.getStatus());
        assertNull(pending.getReviewedBy());
        assertNull(pending.getReviewedAt());
        assertNull(pending.getActiveTestCaseDirectoryId());
        verify(storageService).deleteSnapshotDirectory(anyString());
        assertEquals(404, send("GET", path, null, null).statusCode());

        assertEquals(204, send("POST", path + "/approve", null, problemManagerToken).statusCode());
        var published = problems.findById(id).orElseThrow();
        assertEquals(ProblemStatus.PUBLISHED, published.getStatus());
        assertNotNull(published.getReviewedBy());
        assertNotNull(published.getReviewedAt());
        assertNotNull(published.getActiveTestCaseDirectoryId());
        assertTrue(published.isTestCasesSynced());
        verify(storageService, times(2)).writeInfo(anyString(), anyMap(), eq(false));
    }

    @Test
    void ownerCanWithdrawAndResubmitWithoutAllowingAStaleApproval() throws Exception {
        long id = publishMemberProblem(List.of(sample()));
        long revisionId = createRevision(id);
        String path = "/api/problems/" + revisionId;
        assertEquals(204, send("POST", path + "/submit-review", null, memberToken).statusCode());
        var firstToken = problems.findById(revisionId).orElseThrow().getReviewToken();
        assertNotNull(firstToken);
        assertEquals(403, send("POST", path + "/withdraw-review", null, adminToken).statusCode());
        assertEquals(204, send("POST", path + "/withdraw-review?expectedReviewToken=" + firstToken,
                null, memberToken).statusCode());
        assertEquals(ProblemStatus.DRAFT, problems.findById(revisionId).orElseThrow().getStatus());
        assertEquals(409, send("POST", path + "/approve", null, problemManagerToken).statusCode());

        var payload = problemPayload();
        payload.put("title", "Edited after withdrawal");
        assertEquals(200, send("PUT", path, payload, memberToken).statusCode());
        assertEquals(204, send("POST", path + "/submit-review", null, memberToken).statusCode());
        var secondToken = problems.findById(revisionId).orElseThrow().getReviewToken();
        assertNotEquals(firstToken, secondToken);
        var stale = send("POST", path + "/approve?expectedReviewToken=" + firstToken, null, problemManagerToken);
        assertEquals(409, stale.statusCode(), stale.body());
        assertTrue(stale.body().contains("CODE_PROBLEM_REVIEW_VERSION_CHANGED"));
        assertEquals("A plus B", problems.findById(id).orElseThrow().getTitle());
        assertEquals(204, send("POST", path + "/approve?expectedReviewToken=" + secondToken,
                null, problemManagerToken).statusCode());
        assertEquals("Edited after withdrawal", problems.findById(id).orElseThrow().getTitle());
    }

    @Test
    void revisionKeepsPublishedContentAndCasesUntilSuccessfulApproval() throws Exception {
        long id = publishMemberProblem(List.of(sample()));
        String path = "/api/problems/" + id;
        String originalSnapshot = problems.findById(id).orElseThrow().getActiveTestCaseDirectoryId();
        assertEquals(409, send("POST", casesPath(id), hidden(), memberToken).statusCode());
        assertEquals(409, send("PUT", path, problemPayload(), adminToken).statusCode());
        String otherToken = token("unrelatedmember", "USER");
        assertEquals(403, send("POST", path + "/revisions", null, otherToken).statusCode());

        long revisionId = createRevision(id);
        assertEquals(revisionId, createRevision(id));
        String revisionPath = "/api/problems/" + revisionId;
        assertEquals(404, send("GET", revisionPath, null, otherToken).statusCode());
        assertEquals(403, send("GET", revisionPath + "/authoring", null, otherToken).statusCode());
        assertEquals(403, send("GET", casesPath(revisionId), null, otherToken).statusCode());

        var payload = problemPayload();
        payload.put("title", "Revised problem");
        payload.put("slug", "revised-problem");
        assertEquals(200, send("PUT", revisionPath, payload, memberToken).statusCode());
        assertEquals(201, send("POST", casesPath(revisionId), hidden(), memberToken).statusCode());
        assertEquals(204, send("POST", revisionPath + "/submit-review", null, memberToken).statusCode());
        assertEquals(409, send("POST", casesPath(revisionId), hidden(), adminToken).statusCode());
        assertEquals(1, testCases.countByProblemId(id));
        assertEquals(originalSnapshot, problems.findById(id).orElseThrow().getActiveTestCaseDirectoryId());

        assertEquals(204, send("POST", revisionPath + "/reject",
                Map.of("reviewNote", "Please verify the boundary case."), problemManagerToken).statusCode());
        assertEquals("A plus B", problems.findById(id).orElseThrow().getTitle());
        assertEquals(204, send("POST", revisionPath + "/submit-review", null, memberToken).statusCode());

        doThrow(new IOException("Storage unavailable")).doNothing()
                .when(storageService).writeInfo(anyString(), anyMap(), eq(false));
        assertEquals(503, send("POST", revisionPath + "/approve", null, problemManagerToken).statusCode());
        assertEquals(ProblemStatus.PENDING_REVIEW, problems.findById(revisionId).orElseThrow().getStatus());
        assertEquals(1, testCases.countByProblemId(id));
        assertEquals(originalSnapshot, problems.findById(id).orElseThrow().getActiveTestCaseDirectoryId());
        assertEquals("A plus B", problems.findById(id).orElseThrow().getTitle());

        assertEquals(204, send("POST", revisionPath + "/approve", null, problemManagerToken).statusCode());
        var published = problems.findById(id).orElseThrow();
        assertEquals(ProblemStatus.PUBLISHED, published.getStatus());
        assertEquals("revised-problem", published.getSlug());
        assertNotEquals(originalSnapshot, published.getActiveTestCaseDirectoryId());
        assertEquals(2, testCases.countByProblemId(id));
        assertTrue(problems.findById(revisionId).isEmpty());

        var publicDetail = send("GET", path, null, otherToken);
        assertEquals(200, publicDetail.statusCode(), publicDetail.body());
        assertEquals("Revised problem", mapper.readTree(publicDetail.body()).get("title").asString());
        assertEquals(1, mapper.readTree(publicDetail.body()).get("testCases").size());
    }

    @Test
    void authoredListOnlyReturnsCurrentUsersProblemsAndFiltersStatus() throws Exception {
        long publishedId = publishMemberProblem(List.of(sample()));
        var draft = problemPayload();
        draft.put("slug", "member-draft");
        var created = send("POST", "/api/problems", draft, memberToken);
        assertEquals(201, created.statusCode(), created.body());
        long draftId = mapper.readTree(created.body()).get("id").asLong();
        draft.put("slug", "admin-draft");
        assertEquals(201, send("POST", "/api/problems", draft, adminToken).statusCode());

        String path = "/api/problems/me/authored";
        assertEquals(401, send("GET", path, null, null).statusCode());
        var all = send("GET", path + "?size=1", null, memberToken);
        assertEquals(200, all.statusCode(), all.body());
        assertEquals(2, mapper.readTree(all.body()).get("totalElements").asInt());
        assertEquals(1, mapper.readTree(all.body()).get("content").size());

        var draftOnly = send("GET", path + "?status=DRAFT", null, memberToken);
        assertEquals(200, draftOnly.statusCode(), draftOnly.body());
        assertEquals(1, mapper.readTree(draftOnly.body()).get("totalElements").asInt());
        assertEquals(draftId, mapper.readTree(draftOnly.body()).at("/content/0/id").asLong());

        var publishedOnly = send("GET", path + "?status=PUBLISHED", null, memberToken);
        assertEquals(200, publishedOnly.statusCode(), publishedOnly.body());
        assertEquals(publishedId, mapper.readTree(publishedOnly.body()).at("/content/0/id").asLong());
    }

    @Test
    void publishedProblemOnlyResyncsWhenSpjConfigurationChanges() throws Exception {
        long id = publishMemberProblem(List.of(sample()));
        String path = "/api/problems/" + id;
        var before = problems.findById(id).orElseThrow();
        clearInvocations(storageService);

        var payload = problemPayload();
        payload.put("title", "Updated title");
        payload.put("spjEnabled", false);
        approveRevisionWithEdits(id, payload);
        var edited = problems.findById(id).orElseThrow();
        assertEquals("Updated title", edited.getTitle());
        assertEquals(before.getActiveTestCaseDirectoryId(), edited.getActiveTestCaseDirectoryId());
        assertEquals(before.getLastSyncAt(), edited.getLastSyncAt());
        assertTrue(edited.isTestCasesSynced());
        verifyNoInteractions(storageService);

        payload.put("spjEnabled", true);
        payload.put("spjSource", "checker source");
        approveRevisionWithEdits(id, payload);
        var resynced = problems.findById(id).orElseThrow();
        assertNotEquals(before.getActiveTestCaseDirectoryId(), resynced.getActiveTestCaseDirectoryId());
        assertEquals("checker source", resynced.getActiveSpjSource());
        verify(storageService).writeInfo(eq(resynced.getActiveTestCaseDirectoryId()), anyMap(), eq(true));

        var authoring = send("GET", path + "/authoring", null, memberToken);
        assertEquals(200, authoring.statusCode(), authoring.body());
        assertEquals("checker source", mapper.readTree(authoring.body()).get("spjSource").asString());
        var publicDetail = send("GET", path, null, memberToken);
        assertEquals(200, publicDetail.statusCode(), publicDetail.body());
        assertFalse(mapper.readTree(publicDetail.body()).has("spjSource"));
    }

    @Test
    void publishedCasesCanOnlyBeDeletedViaRevisionWithAtLeastOneCase() throws Exception {
        long id = publishMemberProblem(List.of(sample(), hidden()));
        String cases = casesPath(id);
        var originalIds = testCases.findByProblemIdOrderByOrderIndexAscIdAsc(id)
                .stream().map(testCase -> testCase.getId()).toList();
        assertEquals(409, send("DELETE", cases + "/" + originalIds.getFirst(), null, adminToken).statusCode());
        assertEquals(2, testCases.countByProblemId(id));

        long revisionId = createRevision(id);
        var revisionIds = testCases.findByProblemIdOrderByOrderIndexAscIdAsc(revisionId)
                .stream().map(testCase -> testCase.getId()).toList();
        var deleted = send("POST", casesPath(revisionId) + "/batch-delete", Map.of("ids", revisionIds), memberToken);
        assertEquals(204, deleted.statusCode(), deleted.body());
        assertEquals(400, send("POST", "/api/problems/" + revisionId + "/submit-review", null, memberToken).statusCode());
        assertEquals(2, testCases.countByProblemId(id));
    }

    @Test
    void ownerCanRetryFailedSyncAfterCooldownAndOldSnapshotStaysActive() throws Exception {
        long id = publishMemberProblem(List.of(sample()));
        String cases = casesPath(id);
        String originalSnapshot = problems.findById(id).orElseThrow().getActiveTestCaseDirectoryId();
        assertEquals(409, send("POST", cases + "/sync", null, memberToken).statusCode());

        doThrow(new IOException("Storage unavailable"))
                .when(storageService).writeInfo(anyString(), anyMap(), eq(false));
        jdbc.update("update problems set sync_status = 'PENDING' where id = ?", id);
        expireSyncCooldown(id);
        assertEquals(503, send("POST", cases + "/sync", null, memberToken).statusCode());
        var failed = problems.findById(id).orElseThrow();
        assertEquals(originalSnapshot, failed.getActiveTestCaseDirectoryId());
        assertEquals(ProblemStatus.PUBLISHED, failed.getStatus());
        verify(storageService, never()).deleteSnapshotDirectory(originalSnapshot);

        var status = send("GET", cases + "/status", null, memberToken);
        assertEquals(200, status.statusCode(), status.body());
        var state = mapper.readTree(status.body());
        assertEquals("FAILED", state.get("syncStatus").asString());
        assertFalse(state.get("lastSyncAt").isNull());
        assertFalse(state.get("synced").asBoolean());

        String otherMember = token("othermember", "USER");
        assertEquals(403, send("POST", cases + "/sync", null, otherMember).statusCode());
        assertEquals(403, send("GET", cases + "/status", null, otherMember).statusCode());

        var limited = send("POST", cases + "/sync", null, memberToken);
        assertEquals(429, limited.statusCode(), limited.body());
        long retryAfter = Long.parseLong(limited.headers().firstValue("Retry-After").orElseThrow());
        assertTrue(retryAfter > 0 && retryAfter <= 60);
        verify(storageService, times(2)).writeInfo(anyString(), anyMap(), eq(false));

        expireSyncCooldown(id);
        var retryFailure = send("POST", cases + "/sync", null, memberToken);
        assertEquals(503, retryFailure.statusCode(), retryFailure.body());
        assertEquals(originalSnapshot, problems.findById(id).orElseThrow().getActiveTestCaseDirectoryId());
        assertEquals(429, send("POST", cases + "/sync", null, memberToken).statusCode());

        expireSyncCooldown(id);
        doNothing().when(storageService).writeInfo(anyString(), anyMap(), eq(false));
        assertEquals(204, send("POST", cases + "/sync", null, memberToken).statusCode());
        var synced = problems.findById(id).orElseThrow();
        assertTrue(synced.isTestCasesSynced());
        assertNotEquals(originalSnapshot, synced.getActiveTestCaseDirectoryId());
    }

    private long createRevision(long id) throws Exception {
        var created = send("POST", "/api/problems/" + id + "/revisions", null, memberToken);
        assertEquals(201, created.statusCode(), created.body());
        var body = mapper.readTree(created.body());
        assertEquals(id, body.get("revisionOf").asLong());
        return body.get("id").asLong();
    }

    private void approveRevisionWithEdits(long id, Map<String, Object> payload) throws Exception {
        String path = "/api/problems/" + createRevision(id);
        assertEquals(200, send("PUT", path, payload, memberToken).statusCode());
        assertEquals(204, send("POST", path + "/submit-review", null, memberToken).statusCode());
        assertEquals(204, send("POST", path + "/approve", null, problemManagerToken).statusCode());
    }

    private long publishMemberProblem(List<Map<String, Object>> cases) throws Exception {
        var payload = problemPayload();
        payload.put("testCases", cases);
        var created = send("POST", "/api/problems", payload, memberToken);
        assertEquals(201, created.statusCode(), created.body());
        long id = mapper.readTree(created.body()).get("id").asLong();
        String path = "/api/problems/" + id;
        assertEquals(204, send("POST", path + "/submit-review", null, memberToken).statusCode());
        assertEquals(204, send("POST", path + "/approve", null, problemManagerToken).statusCode());
        return id;
    }

    private void expireSyncCooldown(long problemId) {
        jdbc.update("update problems set last_sync_at = ? where id = ?",
                java.sql.Timestamp.from(Instant.now().minusSeconds(120)), problemId);
    }

    @Test
    void ownerCanReadReviewProgressAndRejection() throws Exception {
        var payload = problemPayload();
        payload.put("testCases", List.of(sample()));
        var created = send("POST", "/api/problems", payload, memberToken);
        assertEquals(201, created.statusCode(), created.body());
        long id = mapper.readTree(created.body()).get("id").asLong();
        String path = "/api/problems/" + id;
        String otherMember = token("othermember", "USER");

        assertEquals(204, send("POST", path + "/submit-review", null, memberToken).statusCode());
        var pending = send("GET", path + "/authoring", null, memberToken);
        assertEquals(200, pending.statusCode(), pending.body());
        assertEquals("PENDING_REVIEW", mapper.readTree(pending.body()).get("status").asString());
        assertEquals(403, send("PUT", path, problemPayload(), memberToken).statusCode());

        assertEquals(204, send("POST", path + "/reject",
                Map.of("reviewNote", "Add a boundary case."), problemManagerToken).statusCode());
        var rejected = send("GET", path + "/authoring", null, memberToken);
        assertEquals(200, rejected.statusCode(), rejected.body());
        var details = mapper.readTree(rejected.body());
        assertEquals("REJECTED", details.get("status").asString());
        assertEquals("Add a boundary case.", details.get("reviewNote").asString());
        assertEquals(403, send("GET", path + "/authoring", null, otherMember).statusCode());
        assertEquals(404, send("GET", path, null, null).statusCode());
    }

    @Test
    void testCaseMutationRechecksAccessAfterDraftWasSubmitted() throws Exception {
        var payload = problemPayload();
        payload.put("testCases", List.of(sample()));
        var created = send("POST", "/api/problems", payload, memberToken);
        assertEquals(201, created.statusCode(), created.body());
        long id = mapper.readTree(created.body()).get("id").asLong();
        var authentication = new JwtAuthenticationToken(decoder.decode(memberToken));
        var testCase = testCases.findByProblemIdOrderByOrderIndexAscIdAsc(id).getFirst();

        assertTrue(problemAccess.canEditDraft(id, authentication));
        assertEquals(204, send("POST", "/api/problems/" + id + "/submit-review", null, memberToken).statusCode());
        var exception = assertThrows(ResponseStatusException.class,
                () -> testCaseService.delete(id, testCase.getId(), authentication));
        assertEquals(403, exception.getStatusCode().value());
        assertEquals(1, testCases.countByProblemId(id));
    }

    private long problemId() {
        return problems.saveAndFlush(new Problem("Existing", "existing", "Description", 1000, 256)).getId();
    }

    private long classroomProblem(String token, boolean withCases) throws Exception {
        var payload = problemPayload();
        var room = send("POST", "/api/classrooms", Map.of("name", "Testing"), token);
        long roomId = mapper.readTree(room.body()).get("id").asLong();
        payload.put("classroomId", roomId);
        if (withCases) payload.put("testCases", List.of(sample(), hidden()));
        var result = send("POST", "/api/problems", payload, token);
        assertEquals(201, result.statusCode(), result.body());
        var body = mapper.readTree(result.body());
        assertEquals(roomId, body.get("classroomId").asLong());
        assertFalse(body.has("visibility"));
        assertEquals("DRAFT", body.get("status").asString());
        return body.get("id").asLong();
    }

    @Test
    void classroomProblemsRequireClassroomPermissions() throws Exception {
        long id = classroomProblem(memberToken, true);
        String path = "/api/problems/" + id;
        long roomId = problems.findById(id).orElseThrow().getClassroomId();
        String authored = "/api/problems/me/authored?classroomId=" + roomId + "&size=1";
        assertEquals(0, mapper.readTree(send("GET", "/api/problems/me/authored", null, memberToken).body())
                .get("totalElements").asInt());
        var own = mapper.readTree(send("GET", authored, null, memberToken).body());
        assertEquals(1, own.get("totalElements").asInt());
        assertEquals(roomId, own.at("/content/0/classroomId").asLong());
        assertEquals(200, send("GET", path, null, memberToken).statusCode());
        assertEquals(404, send("GET", path, null, null).statusCode());
        var run = Map.of("language", "python", "sourceCode", "print(1)", "input", "");
        for (String other : List.of(adminToken, problemManagerToken, token("other", "USER"))) {
            assertEquals(0, mapper.readTree(send("GET", "/api/problems", null, other).body())
                    .get("totalElements").asInt());
            assertEquals(403, send("GET", authored, null, other).statusCode());
            assertEquals(404, send("GET", path, null, other).statusCode());
            assertEquals(403, send("GET", path + "/authoring", null, other).statusCode());
            assertEquals(403, send("GET", casesPath(id), null, other).statusCode());
            assertEquals(403, send("GET", casesPath(id) + "/status", null, other).statusCode());
            assertEquals(403, send("POST", casesPath(id), hidden(), other).statusCode());
            assertEquals(403, send("POST", casesPath(id) + "/sync", null, other).statusCode());
            assertEquals(403, send("PUT", path, problemPayload(), other).statusCode());
            assertEquals(403, send("DELETE", path, null, other).statusCode());
            assertEquals(403, send("POST", path + "/ready", null, other).statusCode());
            assertEquals(404, send("POST", path + "/run", run, other).statusCode());
        }
        when(judge.run("python", "print(1)", "", 1000, 256))
                .thenReturn(new RunCodeResult(0, "1", 0, 1, 1, null));
        assertEquals(200, send("POST", path + "/run", run, memberToken).statusCode());
        assertEquals(204, send("DELETE", path, null, memberToken).statusCode());
    }

    @Test
    void readyRequiresSuccessfulSyncAndReopeningBeforeChanges() throws Exception {
        long id = classroomProblem(memberToken, false);
        String path = "/api/problems/" + id;
        assertEquals(400, send("POST", path + "/ready", null, memberToken).statusCode());
        assertEquals(201, send("POST", casesPath(id), hidden(), memberToken).statusCode());
        doThrow(new IOException("Storage unavailable")).doNothing()
                .when(storageService).writeInfo(anyString(), anyMap(), eq(false));
        assertEquals(503, send("POST", path + "/ready", null, memberToken).statusCode());
        assertEquals(ProblemStatus.DRAFT, problems.findById(id).orElseThrow().getStatus());
        assertEquals(204, send("POST", path + "/ready", null, memberToken).statusCode());
        var ready = problems.findById(id).orElseThrow();
        assertEquals(ProblemStatus.READY, ready.getStatus());
        assertTrue(ready.isTestCasesSynced());
        assertEquals(200, send("GET", casesPath(id), null, memberToken).statusCode());
        assertEquals(409, send("POST", casesPath(id), hidden(), memberToken).statusCode());
        assertEquals(409, send("PUT", path, problemPayload(), memberToken).statusCode());
        assertEquals(404, send("POST", "/api/submissions", Map.of("problemId", id,
                "language", "python", "sourceCode", "print(1)"), adminToken).statusCode());
        assertEquals(204, send("POST", path + "/reopen-draft", null, memberToken).statusCode());
        assertEquals(200, send("PUT", path, problemPayload(), memberToken).statusCode());
        var payload = problemPayload();
        payload.put("classroomId", 999999L);
        assertEquals(409, send("PUT", path, payload, memberToken).statusCode());
    }

    @Test
    void classroomDraftNeedsAnIndependentCopyForPublication() throws Exception {
        long id = classroomProblem(adminToken, true);
        String path = "/api/problems/" + id;
        assertEquals(404, send("POST", path + "/approve", null, adminToken).statusCode());
        assertEquals(409, send("POST", path + "/submit-review", null, adminToken).statusCode());
        assertEquals(204, send("POST", path + "/ready", null, adminToken).statusCode());
        var copy = send("POST", path + "/public-draft", Map.of("slug", "public-copy"), adminToken);
        assertEquals(201, copy.statusCode(), copy.body());
        var body = mapper.readTree(copy.body());
        assertFalse(body.has("visibility"));
        assertNull(problems.findById(body.get("id").asLong()).orElseThrow().getClassroomId());
        assertEquals("DRAFT", body.get("status").asString());
        long copyId = body.get("id").asLong();
        assertNotEquals(id, copyId);
        assertEquals(2, testCases.countByProblemId(copyId));
        assertEquals(204, send("POST", "/api/problems/" + copyId + "/submit-review", null, adminToken).statusCode());
        assertEquals(ProblemStatus.READY, problems.findById(id).orElseThrow().getStatus());
        assertEquals(404, send("GET", path, null, problemManagerToken).statusCode());
    }

    private Map<String, Object> problemPayload() {
        var payload = new java.util.LinkedHashMap<String, Object>();
        payload.put("title", "A plus B"); payload.put("slug", "a-plus-b");
        payload.put("description", "Print a + b.");
        return payload;
    }

    private Map<String, Object> sample() {
        return Map.of("input", "1 2\n", "expectedOutput", "3\n", "isSample", true);
    }
    private Map<String, Object> hidden() {
        return Map.of("input", "999 1\n", "expectedOutput", "1000\n");
    }
    private String casesPath(long id) { return "/api/problems/" + id + "/test-cases"; }
    private HttpResponse<String> upload(String path, String token, String manifestName, boolean includeOutput)
            throws Exception {
        String part = "--cf-boundary\r\nContent-Disposition: form-data; name=\"files\"; filename=\"";
        StringBuilder body = new StringBuilder(part).append("sum.in\"\r\n\r\n1 2\r\n");
        if (includeOutput) body.append(part).append("sum.out\"\r\n\r\n3\r\n");
        if (manifestName != null) {
            var entry = Map.of("name", manifestName, "isSample", false, "orderIndex", 0);
            body.append("--cf-boundary\r\nContent-Disposition: form-data; name=\"manifest\"\r\n")
                    .append("Content-Type: application/json\r\n\r\n")
                    .append(mapper.writeValueAsString(Map.of("testCases", List.of(entry)))).append("\r\n");
        }
        body.append("--cf-boundary--\r\n");
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "multipart/form-data; boundary=cf-boundary")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void previewIsReadOnlyAndImportedCasesCanBeInspectedAndUpdated() throws Exception {
        var draft = send("POST", "/api/problems", problemPayload(), memberToken);
        assertEquals(201, draft.statusCode(), draft.body());
        long id = mapper.readTree(draft.body()).get("id").asLong();
        String path = casesPath(id);
        var preview = upload(path + "/import/preview", memberToken, null, true);
        assertEquals(200, preview.statusCode(), preview.body());
        assertEquals("sum", mapper.readTree(preview.body()).at("/testCases/0/name").asString());
        assertEquals(0, testCases.countByProblemId(id));

        var imported = upload(path + "/import", memberToken, "sum", true);
        assertEquals(201, imported.statusCode(), imported.body());
        assertEquals(1, mapper.readTree(imported.body()).get("createdCount").asInt());
        var page = send("GET", path + "/summaries?size=1", null, memberToken);
        assertEquals(200, page.statusCode(), page.body());
        var summary = mapper.readTree(page.body()).at("/content/0");
        assertFalse(summary.has("input"));
        assertFalse(summary.get("isSample").asBoolean());
        long caseId = summary.get("id").asLong();
        var update = Map.of("ids", List.of(caseId), "isSample", true);
        assertEquals(204, send("PATCH", path + "/batch", update, memberToken).statusCode());
        var detail = send("GET", path + "/" + caseId, null, memberToken);
        assertEquals(200, detail.statusCode(), detail.body());
        var saved = mapper.readTree(detail.body());
        assertEquals("1 2", saved.get("input").asString());
        assertEquals("3", saved.get("expectedOutput").asString());
        assertTrue(saved.get("isSample").asBoolean());
    }

    @Test
    void rejectsIncompleteUnauthorizedAndMismatchedImportsWithoutWriting() throws Exception {
        var draft = send("POST", "/api/problems", problemPayload(), memberToken);
        long id = mapper.readTree(draft.body()).get("id").asLong();
        String path = casesPath(id) + "/import";
        String other = token("outsider", "USER");
        assertEquals(403, upload(path, other, "sum", true).statusCode());
        assertEquals(400, upload(path + "/preview", memberToken, null, false).statusCode());
        assertEquals(400, upload(path, memberToken, "missing", true).statusCode());
        assertEquals(0, testCases.countByProblemId(id));
    }


    private String token(String username, String role) {
        jdbc.update("insert into users(username,email,password_hash,role,enabled,must_change_password,token_version,created_at,updated_at) values (?,?,?,?,true,false,0,current_timestamp,current_timestamp)",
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
