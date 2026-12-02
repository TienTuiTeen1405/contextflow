package com.contextflow.sot;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.context.dto.CompiledContextResult;
import com.contextflow.context.dto.ContentBlockDto;
import com.contextflow.context.dto.ContextCompileRequest;
import com.contextflow.context.dto.ContextSourceItemDto;
import com.contextflow.context.service.ContextCompilerService;
import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.support.Pg16TestFixtures;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(
        properties = {
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties",
            "contextflow.knowledge.outbox.scheduling-enabled=false"
        })
@AutoConfigureMockMvc
@ActiveProfiles("local-demo")
@Testcontainers
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class SotDecisionIntegrationTest {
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
    private final ContextCompilerService contextCompiler;

    private UUID projectId;
    private UUID conversationId;
    private UUID mainStageId;
    private UUID mainTurnId;
    private UUID kbItemId;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @BeforeEach
    void setup() {
        jdbc.update("DELETE FROM contextflow.operation_receipts");
        jdbc.update("DELETE FROM contextflow.sot_decision_evidences");
        jdbc.update("DELETE FROM contextflow.sot_decisions");
        jdbc.update("DELETE FROM contextflow.tombstones");
        jdbc.update("DELETE FROM contextflow.knowledge_items");
        jdbc.update("DELETE FROM contextflow.projects");

        Pg16TestFixtures.ensureUser(jdbc, DEMO_USER, "demo@contextflow.local", "Demo User");
        projectId = Pg16TestFixtures.insertProject(jdbc, DEMO_USER, "SoT Project", "ACTIVE");
        conversationId = Pg16TestFixtures.insertConversation(jdbc, projectId, "Conv 1");
        mainStageId =
                Pg16TestFixtures.insertMainStage(jdbc, projectId, conversationId, 1, "Stage 1");
        mainTurnId =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        DEMO_USER,
                        projectId,
                        conversationId,
                        mainStageId,
                        null,
                        1L,
                        "Should we use PostgreSQL 16?",
                        "Yes, PostgreSQL 16 with pgvector.");
        kbItemId =
                Pg16TestFixtures.insertKnowledgeItem(
                        jdbc,
                        projectId,
                        "MAIN_TURN",
                        "DB Decision Note",
                        "PostgreSQL 16 is our primary database.",
                        true);
    }

    @Test
    void createAndListSotDecisionWithIdempotencyAndValidation() throws Exception {
        Map<String, Object> body =
                Map.of(
                        "userConfirmed", true,
                        "title", "Primary Database",
                        "scopeDescription", "Core persistence layer",
                        "decisionContent", "Use PostgreSQL 16 with pgvector",
                        "rationale", "Unified relational + vector + FTS storage",
                        "evidences",
                                List.of(
                                        Map.of(
                                                "evidenceKind", "MAIN_TURN",
                                                "evidenceSourceId", mainTurnId.toString(),
                                                "displayLabel", "Stage 1 Turn 1"),
                                        Map.of(
                                                "evidenceKind", "KB_ITEM",
                                                "evidenceSourceId", kbItemId.toString(),
                                                "displayLabel", "DB Decision Note")));

        String idemKey = "sot-create-" + UUID.randomUUID();
        MvcResult created =
                mvc.perform(
                                post("/api/v1/projects/{projectId}/sot-decisions", projectId)
                                        .header("Idempotency-Key", idemKey)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json.writeValueAsString(body)))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.projectId").value(projectId.toString()))
                        .andExpect(jsonPath("$.title").value("Primary Database"))
                        .andExpect(jsonPath("$.status").value("ACTIVE"))
                        .andExpect(jsonPath("$.evidenceStatus").value("AVAILABLE"))
                        .andExpect(jsonPath("$.evidences", hasSize(2)))
                        .andReturn();

        JsonNode createdNode = json.readTree(created.getResponse().getContentAsString());
        String createdId = createdNode.get("id").asText();

        // Idempotent replay with same key + same payload returns same decision id
        mvc.perform(
                        post("/api/v1/projects/{projectId}/sot-decisions", projectId)
                                .header("Idempotency-Key", idemKey)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(createdId));

        // Same key with different payload -> 409 IDEMPOTENCY_KEY_REUSED
        Map<String, Object> altered =
                Map.of(
                        "userConfirmed", true,
                        "title", "Different Title",
                        "scopeDescription", "Core persistence layer",
                        "decisionContent", "Use PostgreSQL 16",
                        "rationale", "Changed",
                        "evidences",
                                List.of(
                                        Map.of(
                                                "evidenceKind",
                                                "MAIN_TURN",
                                                "evidenceSourceId",
                                                mainTurnId.toString())));
        mvc.perform(
                        post("/api/v1/projects/{projectId}/sot-decisions", projectId)
                                .header("Idempotency-Key", idemKey)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(altered)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("IDEMPOTENCY_KEY_REUSED"));

        // GET defaults to ACTIVE
        mvc.perform(get("/api/v1/projects/{projectId}/sot-decisions", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value(createdId))
                .andExpect(jsonPath("$.items[0].evidenceStatus").value("AVAILABLE"))
                .andExpect(jsonPath("$.items[0].evidences", hasSize(2)));

        // userConfirmed=false -> 400 VALIDATION_ERROR
        Map<String, Object> unconfirmed =
                Map.of(
                        "userConfirmed", false,
                        "title", "Unconfirmed",
                        "scopeDescription", "Scope",
                        "decisionContent", "Content",
                        "rationale", "Reason",
                        "evidences",
                                List.of(
                                        Map.of(
                                                "evidenceKind",
                                                "MAIN_TURN",
                                                "evidenceSourceId",
                                                mainTurnId.toString())));
        mvc.perform(
                        post("/api/v1/projects/{projectId}/sot-decisions", projectId)
                                .header("Idempotency-Key", "sot-unconfirmed-" + UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(unconfirmed)))
                .andExpect(status().isBadRequest());

        assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.sot_decisions WHERE project_id = ?",
                        Integer.class,
                        projectId));
    }

    @Test
    void rejectsForeignProjectAndDeletingProjectAndForeignEvidence() throws Exception {
        UUID otherUser = UUID.randomUUID();
        Pg16TestFixtures.ensureUser(jdbc, otherUser, "other@contextflow.local", "Other User");
        UUID foreignProject =
                Pg16TestFixtures.insertProject(jdbc, otherUser, "Foreign Project", "ACTIVE");
        UUID foreignConv = Pg16TestFixtures.insertConversation(jdbc, foreignProject, "FC");
        UUID foreignStage =
                Pg16TestFixtures.insertMainStage(jdbc, foreignProject, foreignConv, 1, "FS");
        UUID foreignTurn =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        otherUser,
                        foreignProject,
                        foreignConv,
                        foreignStage,
                        null,
                        1L,
                        "Foreign",
                        "Foreign");

        // Foreign project -> 404
        mvc.perform(get("/api/v1/projects/{projectId}/sot-decisions", foreignProject))
                .andExpect(status().isNotFound());

        // Foreign evidence in own project -> 400/422 (rejected)
        Map<String, Object> foreignEvidenceBody =
                Map.of(
                        "userConfirmed", true,
                        "title", "Bad Evidence",
                        "scopeDescription", "Scope",
                        "decisionContent", "Content",
                        "rationale", "Reason",
                        "evidences",
                                List.of(
                                        Map.of(
                                                "evidenceKind",
                                                "MAIN_TURN",
                                                "evidenceSourceId",
                                                foreignTurn.toString())));
        mvc.perform(
                        post("/api/v1/projects/{projectId}/sot-decisions", projectId)
                                .header("Idempotency-Key", "sot-foreign-ev-" + UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(foreignEvidenceBody)))
                .andExpect(status().isBadRequest());

        // DELETING project -> 409 PROJECT_DELETING
        UUID deletingProject =
                Pg16TestFixtures.insertProject(jdbc, DEMO_USER, "Deleting Project", "DELETING");
        mvc.perform(get("/api/v1/projects/{projectId}/sot-decisions", deletingProject))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("PROJECT_DELETING"));
    }

    @Test
    void supersedeTransitionsOldDecisionAndEnforcesSingleSuccessorWithoutMutatingMainTurn()
            throws Exception {
        String originalAssistantText =
                jdbc.queryForObject(
                        "SELECT assistant_text FROM contextflow.turns WHERE id = ?",
                        String.class,
                        mainTurnId);

        Map<String, Object> v1Body =
                Map.of(
                        "userConfirmed", true,
                        "title", "Vector Index",
                        "scopeDescription", "KB Retrieval",
                        "decisionContent", "Use IVFFlat index",
                        "rationale", "Initial baseline",
                        "evidences",
                                List.of(
                                        Map.of(
                                                "evidenceKind",
                                                "MAIN_TURN",
                                                "evidenceSourceId",
                                                mainTurnId.toString())));

        MvcResult v1Res =
                mvc.perform(
                                post("/api/v1/projects/{projectId}/sot-decisions", projectId)
                                        .header("Idempotency-Key", "sot-v1-" + UUID.randomUUID())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json.writeValueAsString(v1Body)))
                        .andExpect(status().isCreated())
                        .andReturn();
        UUID v1Id =
                UUID.fromString(
                        json.readTree(v1Res.getResponse().getContentAsString()).get("id").asText());

        Map<String, Object> v2Body =
                Map.of(
                        "userConfirmed", true,
                        "title", "Vector Index",
                        "scopeDescription", "KB Retrieval",
                        "decisionContent", "Use HNSW with relaxed_order",
                        "rationale", "Better recall and filtered scan",
                        "evidences",
                                List.of(
                                        Map.of(
                                                "evidenceKind",
                                                "KB_ITEM",
                                                "evidenceSourceId",
                                                kbItemId.toString())));

        String supersedeKey = "sot-sup-" + UUID.randomUUID();
        MvcResult v2Res =
                mvc.perform(
                                post(
                                                "/api/v1/projects/{projectId}/sot-decisions/{decisionId}/supersede",
                                                projectId,
                                                v1Id)
                                        .header("Idempotency-Key", supersedeKey)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json.writeValueAsString(v2Body)))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.status").value("ACTIVE"))
                        .andExpect(jsonPath("$.supersedesDecisionId").value(v1Id.toString()))
                        .andExpect(
                                jsonPath("$.decisionContent").value("Use HNSW with relaxed_order"))
                        .andReturn();
        String v2Id = json.readTree(v2Res.getResponse().getContentAsString()).get("id").asText();

        // Idempotent replay
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/sot-decisions/{decisionId}/supersede",
                                        projectId,
                                        v1Id)
                                .header("Idempotency-Key", supersedeKey)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(v2Body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(v2Id));

        // Second supersede of already-SUPERSEDED decision -> 409 CONFLICT_STALE_REVISION
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/sot-decisions/{decisionId}/supersede",
                                        projectId,
                                        v1Id)
                                .header("Idempotency-Key", "sot-sup-dup-" + UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(v2Body)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONFLICT_STALE_REVISION"));

        // Default GET -> only ACTIVE (v2)
        mvc.perform(get("/api/v1/projects/{projectId}/sot-decisions", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value(v2Id));

        // Historical GET -> both v2 (ACTIVE) and v1 (SUPERSEDED)
        mvc.perform(
                        get("/api/v1/projects/{projectId}/sot-decisions", projectId)
                                .param("includeHistorical", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)));

        // Main turn untouched
        assertEquals(
                originalAssistantText,
                jdbc.queryForObject(
                        "SELECT assistant_text FROM contextflow.turns WHERE id = ?",
                        String.class,
                        mainTurnId));
    }

    @Test
    void revokeTransitionsToRevokedBlocksRepeatAndPreservesUnavailableEvidence() throws Exception {
        Map<String, Object> body =
                Map.of(
                        "userConfirmed", true,
                        "title", "Cache Policy",
                        "scopeDescription", "API Layer",
                        "decisionContent", "No caching",
                        "rationale", "Keep simple",
                        "evidences",
                                List.of(
                                        Map.of(
                                                "evidenceKind",
                                                "MAIN_TURN",
                                                "evidenceSourceId",
                                                mainTurnId.toString())));

        MvcResult created =
                mvc.perform(
                                post("/api/v1/projects/{projectId}/sot-decisions", projectId)
                                        .header("Idempotency-Key", "sot-rev-c-" + UUID.randomUUID())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json.writeValueAsString(body)))
                        .andExpect(status().isCreated())
                        .andReturn();
        UUID decisionId =
                UUID.fromString(
                        json.readTree(created.getResponse().getContentAsString())
                                .get("id")
                                .asText());

        // Simulate tombstone / UNAVAILABLE evidence
        UUID tombstoneId =
                Pg16TestFixtures.insertTombstone(
                        jdbc, projectId, "TURN", mainTurnId, "Deleted Turn 1");
        jdbc.update(
                """
                UPDATE contextflow.sot_decision_evidences
                SET evidence_status = 'UNAVAILABLE', tombstone_id = ?
                WHERE project_id = ? AND decision_id = ?
                """,
                tombstoneId,
                projectId,
                decisionId);

        mvc.perform(get("/api/v1/projects/{projectId}/sot-decisions", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].evidenceStatus").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.items[0].evidences[0].evidenceStatus").value("UNAVAILABLE"))
                .andExpect(
                        jsonPath("$.items[0].evidences[0].tombstoneId")
                                .value(tombstoneId.toString()));

        String revokeKey = "sot-rev-" + UUID.randomUUID();
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/sot-decisions/{decisionId}/revoke",
                                        projectId,
                                        decisionId)
                                .header("Idempotency-Key", revokeKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVOKED"));

        // Idempotent replay of revoke
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/sot-decisions/{decisionId}/revoke",
                                        projectId,
                                        decisionId)
                                .header("Idempotency-Key", revokeKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVOKED"));

        // Second revoke with new key -> 409
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/sot-decisions/{decisionId}/revoke",
                                        projectId,
                                        decisionId)
                                .header("Idempotency-Key", "sot-rev-2-" + UUID.randomUUID()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONFLICT_STALE_REVISION"));

        // Default GET excludes REVOKED; includeHistorical includes REVOKED
        mvc.perform(get("/api/v1/projects/{projectId}/sot-decisions", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));

        mvc.perform(
                        get("/api/v1/projects/{projectId}/sot-decisions", projectId)
                                .param("includeHistorical", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].status").value("REVOKED"));
    }

    @Test
    void contextCompilerUsesRealSourceOfTruthPortRespectingTimeScopeAndEvidenceStatus()
            throws Exception {
        // 1. Create v1 -> supersede with v2 (so v1=SUPERSEDED, v2=ACTIVE)
        Map<String, Object> v1Body =
                Map.of(
                        "userConfirmed", true,
                        "title", "Auth Mechanism",
                        "scopeDescription", "Backend Security",
                        "decisionContent", "Use session cookies",
                        "rationale", "Initial prototype",
                        "evidences",
                                List.of(
                                        Map.of(
                                                "evidenceKind",
                                                "MAIN_TURN",
                                                "evidenceSourceId",
                                                mainTurnId.toString())));
        MvcResult v1Res =
                mvc.perform(
                                post("/api/v1/projects/{projectId}/sot-decisions", projectId)
                                        .header("Idempotency-Key", "sot-cc-v1-" + UUID.randomUUID())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json.writeValueAsString(v1Body)))
                        .andExpect(status().isCreated())
                        .andReturn();
        UUID v1Id =
                UUID.fromString(
                        json.readTree(v1Res.getResponse().getContentAsString()).get("id").asText());

        Map<String, Object> v2Body =
                Map.of(
                        "userConfirmed", true,
                        "title", "Auth Mechanism",
                        "scopeDescription", "Backend Security",
                        "decisionContent", "Use stateless JWT",
                        "rationale", "Microservice ready",
                        "evidences",
                                List.of(
                                        Map.of(
                                                "evidenceKind",
                                                "KB_ITEM",
                                                "evidenceSourceId",
                                                kbItemId.toString())));
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/sot-decisions/{decisionId}/supersede",
                                        projectId,
                                        v1Id)
                                .header("Idempotency-Key", "sot-cc-v2-" + UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(v2Body)))
                .andExpect(status().isCreated());

        // 2. Create and revoke another decision (must NEVER be retrieved)
        Map<String, Object> revokedBody =
                Map.of(
                        "userConfirmed", true,
                        "title", "Legacy Logging",
                        "scopeDescription", "Ops",
                        "decisionContent", "Log to local file only",
                        "rationale", "Temp",
                        "evidences",
                                List.of(
                                        Map.of(
                                                "evidenceKind",
                                                "MAIN_TURN",
                                                "evidenceSourceId",
                                                mainTurnId.toString())));
        MvcResult revRes =
                mvc.perform(
                                post("/api/v1/projects/{projectId}/sot-decisions", projectId)
                                        .header("Idempotency-Key", "sot-cc-r-" + UUID.randomUUID())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json.writeValueAsString(revokedBody)))
                        .andExpect(status().isCreated())
                        .andReturn();
        UUID revokedId =
                UUID.fromString(
                        json.readTree(revRes.getResponse().getContentAsString())
                                .get("id")
                                .asText());
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/sot-decisions/{decisionId}/revoke",
                                        projectId,
                                        revokedId)
                                .header("Idempotency-Key", "sot-cc-rev-" + UUID.randomUUID()))
                .andExpect(status().isOk());

        // Mark v1 evidence UNAVAILABLE to verify linkStatus preservation
        UUID tombstoneId =
                Pg16TestFixtures.insertTombstone(
                        jdbc, projectId, "TURN", mainTurnId, "Deleted Turn");
        jdbc.update(
                """
                UPDATE contextflow.sot_decision_evidences
                SET evidence_status = 'UNAVAILABLE', tombstone_id = ?
                WHERE project_id = ? AND decision_id = ?
                """,
                tombstoneId,
                projectId,
                v1Id);

        // 3. Compile CURRENT query -> only ACTIVE (v2), no SOT_NOT_CONFIGURED degradation
        SecurityContextHolder.getContext()
                .setAuthentication(
                        new UsernamePasswordAuthenticationToken(
                                new LocalDemoIdentity.DemoPrincipal(DEMO_USER), null, List.of()));
        CompiledContextResult currentResult =
                contextCompiler.compile(
                        ContextCompileRequest.builder()
                                .projectId(projectId)
                                .conversationId(conversationId)
                                .mainStageId(mainStageId)
                                .currentUserContentBlocks(
                                        List.of(ContentBlockDto.textBlock("What auth do we use?")))
                                .build());

        List<ContextSourceItemDto> currentSot =
                currentResult.getPromptEnvelope().getKnowledgeAndEvidence().getSourceOfTruth();
        assertEquals(1, currentSot.size());
        assertEquals("sot_1", currentSot.get(0).getSourceRef());
        assertEquals("SOT_RECORD", currentSot.get(0).getSourceType());
        assertEquals("SOURCE_OF_TRUTH", currentSot.get(0).getAuthority());
        assertEquals("AVAILABLE", currentSot.get(0).getSourceLinkStatus());
        assertEquals(true, currentSot.get(0).getContent().contains("Use stateless JWT"));
        assertEquals(
                false,
                currentResult
                        .getPromptEnvelope()
                        .getResponseInstructions()
                        .getDegradedComponents()
                        .stream()
                        .anyMatch(d -> "SOT_LOOKUP".equals(d.getComponent().name())));

        // 4. Compile HISTORICAL_OR_COMPARE query -> ACTIVE + SUPERSEDED (excludes REVOKED)
        CompiledContextResult historicalResult =
                contextCompiler.compile(
                        ContextCompileRequest.builder()
                                .projectId(projectId)
                                .conversationId(conversationId)
                                .mainStageId(mainStageId)
                                .currentUserContentBlocks(
                                        List.of(
                                                ContentBlockDto.textBlock(
                                                        "So sánh quyết định auth trước đây")))
                                .build());

        assertEquals(
                "HISTORICAL_OR_COMPARE",
                historicalResult
                        .getPromptEnvelope()
                        .getResponseInstructions()
                        .getIntentContext()
                        .getTimeScope());
        List<ContextSourceItemDto> historicalSot =
                historicalResult.getPromptEnvelope().getKnowledgeAndEvidence().getSourceOfTruth();
        assertEquals(2, historicalSot.size());
        assertEquals(
                true,
                historicalSot.stream()
                        .anyMatch(s ->
                                s.getContent().contains("[SUPERSEDED]")
                                        && "UNAVAILABLE".equals(s.getSourceLinkStatus())));
        assertEquals(
                false,
                historicalSot.stream().anyMatch(s -> s.getContent().contains("Legacy Logging")));
    }
}
