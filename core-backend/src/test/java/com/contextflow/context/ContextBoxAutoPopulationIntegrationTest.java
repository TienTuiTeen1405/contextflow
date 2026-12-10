package com.contextflow.context;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.support.Pg16TestFixtures;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.StreamSupport;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(
        properties = {
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties",
            "contextflow.ai.worker.scheduling-enabled=false",
            "contextflow.knowledge.outbox.scheduling-enabled=false"
        })
@AutoConfigureMockMvc
@ActiveProfiles("local-demo")
@Testcontainers
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class ContextBoxAutoPopulationIntegrationTest {
    private static final UUID DEMO_USER = LocalDemoIdentity.USER_ID;

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>(
                    DockerImageName.parse("pgvector/pgvector:0.8.1-pg16")
                            .asCompatibleSubstituteFor("postgres"));

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        properties.add("spring.datasource.username", POSTGRES::getUsername);
        properties.add("spring.datasource.password", POSTGRES::getPassword);
        properties.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        properties.add("spring.flyway.user", POSTGRES::getUsername);
        properties.add("spring.flyway.password", POSTGRES::getPassword);
    }

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    @BeforeEach
    void resetData() {
        jdbc.update("DELETE FROM contextflow.operation_receipts");
        jdbc.update("DELETE FROM contextflow.ai_credentials WHERE owner_scope = 'PLATFORM'");
        jdbc.update("DELETE FROM contextflow.projects");
    }

    @Test
    void workspaceMilestonesAutoPopulateContextBoxAndUpdateSnippets() throws Exception {
        UUID projectId = createProject("Context Box Demo");
        JsonNode conv =
                postJson(
                        "/api/v1/projects/" + projectId + "/conversations",
                        Map.of("title", "Architecture"),
                        201);
        UUID convId = UUID.fromString(conv.get("id").asText());
        UUID stage1Id = UUID.fromString(conv.get("mainStageId").asText());

        List<JsonNode> items = fetchContextBox(projectId);
        assertThat(findItems(items, "MAIN_STAGE", stage1Id))
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.get("linkStatus").asText()).isEqualTo("AVAILABLE");
                    assertThat(item.get("summarySnippet").asText()).contains("Main 1");
                });

        UUID turn1 =
                Pg16TestFixtures.insertTurn(
                        jdbc, DEMO_USER, projectId, convId, stage1Id, null, 1, "Q1", "A1");
        Pg16TestFixtures.insertTurn(
                jdbc, DEMO_USER, projectId, convId, stage1Id, null, 2, "Q2", "A2");

        JsonNode chapter =
                postJson(
                        "/api/v1/projects/"
                                + projectId
                                + "/conversations/"
                                + convId
                                + "/stages/"
                                + stage1Id
                                + "/chapters",
                        Map.of("title", "Storage", "startSequenceNo", 1, "endSequenceNo", 2),
                        201);
        UUID chapterId = UUID.fromString(chapter.get("id").asText());

        UUID summaryId =
                Pg16TestFixtures.insertChapterSummary(
                        jdbc,
                        projectId,
                        convId,
                        stage1Id,
                        chapterId,
                        1,
                        "Initial draft",
                        "DRAFT",
                        null);
        mvc.perform(
                        put(
                                        "/api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/chapters/{chapterId}/summaries/{summaryId}/approve",
                                        projectId,
                                        convId,
                                        stage1Id,
                                        chapterId,
                                        summaryId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsString(
                                                Map.of(
                                                        "text",
                                                        "PostgreSQL 16 chosen for pgvector."))))
                .andExpect(status().isOk());

        items = fetchContextBox(projectId);
        assertThat(findItems(items, "CHAPTER", chapterId))
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.get("linkStatus").asText()).isEqualTo("AVAILABLE");
                    assertThat(item.get("summarySnippet").asText())
                            .contains("PostgreSQL 16 chosen for pgvector.");
                });

        JsonNode branch =
                postJson(
                        "/api/v1/projects/"
                                + projectId
                                + "/conversations/"
                                + convId
                                + "/stages/"
                                + stage1Id
                                + "/sub-branches",
                        Map.of("title", "Compare Redis", "anchorTurnId", turn1.toString()),
                        201);
        UUID branchId = UUID.fromString(branch.get("id").asText());

        mvc.perform(
                        patch(
                                        "/api/v1/projects/{projectId}/conversations/{convId}/sub-branches/{branchId}",
                                        projectId,
                                        convId,
                                        branchId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsString(Map.of("title", "Compare Valkey"))))
                .andExpect(status().isOk());

        UUID branchTurn =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        DEMO_USER,
                        projectId,
                        convId,
                        stage1Id,
                        branchId,
                        1,
                        "Valkey license?",
                        "BSD-3-Clause.");
        postJson(
                "/api/v1/projects/"
                        + projectId
                        + "/conversations/"
                        + convId
                        + "/sub-branches/"
                        + branchId
                        + "/merge-selection",
                Map.of("turnIds", List.of(branchTurn.toString())),
                200);

        JsonNode stage2 =
                postJson(
                        "/api/v1/projects/"
                                + projectId
                                + "/conversations/"
                                + convId
                                + "/stages/"
                                + stage1Id
                                + "/rollover",
                        Map.of("title", "Main 2"),
                        201);
        UUID stage2Id = UUID.fromString(stage2.get("id").asText());

        items = fetchContextBox(projectId);
        assertThat(findItems(items, "SUB_BRANCH", branchId))
                .singleElement()
                .satisfies(item ->
                        assertThat(item.get("summarySnippet").asText())
                                .isEqualTo("Compare Valkey"));
        assertThat(findItems(items, "TURN", branchTurn))
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.get("linkStatus").asText()).isEqualTo("AVAILABLE");
                    assertThat(item.get("summarySnippet").asText()).contains("BSD-3-Clause");
                });
        assertThat(findItems(items, "MAIN_STAGE", stage2Id))
                .singleElement()
                .satisfies(
                        item -> assertThat(item.get("summarySnippet").asText()).contains("Main 2"));
    }

    @Test
    void deletingBranchOrStageMarksAutoPopulatedContextBoxItemsUnavailable() throws Exception {
        UUID projectId = createProject("Context Box Tombstones");
        JsonNode conv =
                postJson(
                        "/api/v1/projects/" + projectId + "/conversations",
                        Map.of("title", "Cleanup"),
                        201);
        UUID convId = UUID.fromString(conv.get("id").asText());
        UUID stage1Id = UUID.fromString(conv.get("mainStageId").asText());

        UUID turn1 =
                Pg16TestFixtures.insertTurn(
                        jdbc, DEMO_USER, projectId, convId, stage1Id, null, 1, "Q1", "A1");
        JsonNode branch =
                postJson(
                        "/api/v1/projects/"
                                + projectId
                                + "/conversations/"
                                + convId
                                + "/stages/"
                                + stage1Id
                                + "/sub-branches",
                        Map.of("title", "Disposable branch", "anchorTurnId", turn1.toString()),
                        201);
        UUID branchId = UUID.fromString(branch.get("id").asText());

        mvc.perform(
                        delete(
                                        "/api/v1/projects/{projectId}/conversations/{convId}/sub-branches/{branchId}",
                                        projectId,
                                        convId,
                                        branchId)
                                .header("Idempotency-Key", "del-branch-ctx"))
                .andExpect(status().isNoContent());

        JsonNode session =
                postJson(
                        "/api/v1/projects/"
                                + projectId
                                + "/conversations/"
                                + convId
                                + "/stages/"
                                + stage1Id
                                + "/deletion-sessions",
                        Map.of(),
                        201);
        UUID sessionId = UUID.fromString(session.get("sessionId").asText());

        postJson(
                "/api/v1/projects/"
                        + projectId
                        + "/deletion-sessions/"
                        + sessionId
                        + "/stages/"
                        + stage1Id
                        + "/skip",
                Map.of("skipWarningAcknowledged", true),
                200);
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/execute",
                                        projectId,
                                        sessionId)
                                .header("Idempotency-Key", "exec-stage-ctx"))
                .andExpect(status().isOk());

        List<JsonNode> items = fetchContextBox(projectId);
        assertThat(findItems(items, "SUB_BRANCH", branchId))
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.get("linkStatus").asText()).isEqualTo("UNAVAILABLE");
                    assertThat(item.get("summarySnippet").isNull()).isTrue();
                    assertThat(item.get("tombstoneId").asText()).isNotBlank();
                });
        assertThat(findItems(items, "MAIN_STAGE", stage1Id))
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.get("linkStatus").asText()).isEqualTo("UNAVAILABLE");
                    assertThat(item.get("summarySnippet").isNull()).isTrue();
                    assertThat(item.get("tombstoneId").asText()).isNotBlank();
                });
    }

    private UUID createProject(String name) throws Exception {
        JsonNode created = postJson("/api/v1/projects", Map.of("name", name), 201);
        return UUID.fromString(created.get("id").asText());
    }

    private JsonNode postJson(String url, Object body, int expectedStatus) throws Exception {
        String raw =
                mvc.perform(
                                post(url)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json.writeValueAsString(body)))
                        .andExpect(status().is(expectedStatus))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(raw);
    }

    private List<JsonNode> fetchContextBox(UUID projectId) throws Exception {
        String raw =
                mvc.perform(get("/api/v1/projects/{projectId}/context-box", projectId))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);
        return StreamSupport.stream(json.readTree(raw).get("items").spliterator(), false).toList();
    }

    private static List<JsonNode> findItems(List<JsonNode> items, String kind, UUID targetId) {
        return items.stream()
                .filter(i ->
                        kind.equals(i.get("targetKind").asText())
                                && targetId.toString().equals(i.get("targetId").asText()))
                .toList();
    }
}
