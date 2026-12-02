package com.contextflow.context;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.support.Pg16TestFixtures;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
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
            "contextflow.knowledge.outbox.scheduling-enabled=false",
            "contextflow.ai.worker.scheduling-enabled=false"
        })
@AutoConfigureMockMvc
@ActiveProfiles("local-demo")
@Testcontainers
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class WorkspaceNavigationIntegrationTest {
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

    private UUID projectId;
    private UUID conversationId;
    private UUID mainStageId;
    private UUID mainTurnId;

    @BeforeEach
    void setup() {
        jdbc.update("DELETE FROM contextflow.context_box_items");
        jdbc.update("DELETE FROM contextflow.sot_decision_evidences");
        jdbc.update("DELETE FROM contextflow.sot_decisions");
        jdbc.update("DELETE FROM contextflow.embedding_outbox");
        jdbc.update("DELETE FROM contextflow.knowledge_chunks");
        jdbc.update("DELETE FROM contextflow.knowledge_items");
        jdbc.update("DELETE FROM contextflow.tombstones");
        jdbc.update("DELETE FROM contextflow.projects");

        Pg16TestFixtures.ensureUser(jdbc, DEMO_USER, "demo@contextflow.local", "Demo User");
        projectId = Pg16TestFixtures.insertProject(jdbc, DEMO_USER, "Nav Project", "ACTIVE");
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
                        "QuantumNeedle user question",
                        "QuantumNeedle assistant answer");
    }

    @Test
    void listContextBoxSuppressesDeletedPreviewAndEnforcesProjectScope() throws Exception {
        UUID conv2 = Pg16TestFixtures.insertConversation(jdbc, projectId, "Conv 2");
        UUID deletedTurnId = UUID.randomUUID();
        UUID tombstoneId =
                Pg16TestFixtures.insertTombstone(
                        jdbc, projectId, "TURN", deletedTurnId, "Deleted Turn 9");

        UUID liveItemId =
                Pg16TestFixtures.insertContextBoxItem(
                        jdbc,
                        projectId,
                        conversationId,
                        "TURN",
                        mainTurnId,
                        "Live preview text",
                        "AVAILABLE",
                        null);
        UUID deletedItemId =
                Pg16TestFixtures.insertContextBoxItem(
                        jdbc,
                        projectId,
                        conv2,
                        "TURN",
                        deletedTurnId,
                        "Secret deleted snippet",
                        "UNAVAILABLE",
                        tombstoneId);

        MvcResult res =
                mvc.perform(get("/api/v1/projects/{projectId}/context-box", projectId))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.items", hasSize(2)))
                        .andExpect(
                                jsonPath("$.items[?(@.id=='" + liveItemId + "')].summarySnippet")
                                        .value("Live preview text"))
                        .andExpect(
                                jsonPath("$.items[?(@.id=='" + liveItemId + "')].linkStatus")
                                        .value("AVAILABLE"))
                        .andExpect(
                                jsonPath("$.items[?(@.id=='" + deletedItemId + "')].linkStatus")
                                        .value("UNAVAILABLE"))
                        .andExpect(
                                jsonPath("$.items[?(@.id=='" + deletedItemId + "')].summarySnippet")
                                        .value(contains(nullValue())))
                        .andExpect(
                                jsonPath("$.items[?(@.id=='" + deletedItemId + "')].tombstoneId")
                                        .value(tombstoneId.toString()))
                        .andExpect(
                                jsonPath("$.items[?(@.id=='" + deletedItemId + "')].tombstoneLabel")
                                        .value("Deleted Turn 9"))
                        .andReturn();
        assertFalse(res.getResponse().getContentAsString().contains("Secret deleted snippet"));

        // Filter by conversationId
        mvc.perform(
                        get("/api/v1/projects/{projectId}/context-box", projectId)
                                .param("conversationId", conversationId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value(liveItemId.toString()));

        // Foreign project -> 404; DELETING project -> 409 PROJECT_DELETING
        UUID otherUser = UUID.randomUUID();
        Pg16TestFixtures.ensureUser(jdbc, otherUser, "other-nav@contextflow.local", "Other");
        UUID foreignProject =
                Pg16TestFixtures.insertProject(jdbc, otherUser, "Foreign Nav", "ACTIVE");
        mvc.perform(get("/api/v1/projects/{projectId}/context-box", foreignProject))
                .andExpect(status().isNotFound());

        UUID deletingProject =
                Pg16TestFixtures.insertProject(jdbc, DEMO_USER, "Deleting Nav", "DELETING");
        mvc.perform(get("/api/v1/projects/{projectId}/context-box", deletingProject))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("PROJECT_DELETING"));
    }

    @Test
    void searchWorkspaceFindsActiveEntitiesAndExcludesSoftDeletedAndTombstones() throws Exception {
        // Live KB item
        Pg16TestFixtures.insertKnowledgeItem(
                jdbc, projectId, "MAIN_TURN", "Live KB", "QuantumNeedle in KB", true);
        // Soft-deleted KB item (must be excluded)
        Pg16TestFixtures.insertKnowledgeItem(
                jdbc, projectId, "MAIN_TURN", "Deleted KB", "QuantumNeedle soft deleted", false);
        // Tombstone (must be excluded)
        Pg16TestFixtures.insertTombstone(
                jdbc, projectId, "TURN", UUID.randomUUID(), "QuantumNeedle tombstone label");

        // Live ACTIVE SoT & REVOKED SoT (REVOKED must be excluded)
        jdbc.update(
                """
                INSERT INTO contextflow.sot_decisions (
                    id, project_id, title, scope_description, decision_content, rationale,
                    status, confirmed_by_user_id
                ) VALUES (?, ?, 'Active SoT', 'Search', 'QuantumNeedle active SoT', 'Reason', 'ACTIVE', ?)
                """,
                UUID.randomUUID(),
                projectId,
                DEMO_USER);
        jdbc.update(
                """
                INSERT INTO contextflow.sot_decisions (
                    id, project_id, title, scope_description, decision_content, rationale,
                    status, confirmed_by_user_id
                ) VALUES (?, ?, 'Revoked SoT', 'Search', 'QuantumNeedle revoked SoT', 'Reason', 'REVOKED', ?)
                """,
                UUID.randomUUID(),
                projectId,
                DEMO_USER);

        // Live Chapter + Approved Summary
        UUID chapterId =
                Pg16TestFixtures.insertChapter(
                        jdbc,
                        projectId,
                        conversationId,
                        mainStageId,
                        1,
                        "QuantumNeedle Chapter",
                        1L,
                        1L);
        Pg16TestFixtures.insertChapterSummary(
                jdbc,
                projectId,
                conversationId,
                mainStageId,
                chapterId,
                1,
                "Approved summary",
                "USER_APPROVED",
                DEMO_USER);

        // Turn inside a DELETING stage (must be excluded)
        UUID deletingStageId =
                Pg16TestFixtures.insertMainStage(
                        jdbc, projectId, conversationId, 2, "Deleting Stage");
        jdbc.update(
                "UPDATE contextflow.main_stages SET status = 'DELETING' WHERE id = ?",
                deletingStageId);
        Pg16TestFixtures.insertTurn(
                jdbc,
                DEMO_USER,
                projectId,
                conversationId,
                deletingStageId,
                null,
                1L,
                "QuantumNeedle deleting stage turn",
                "Should not appear");

        MvcResult searchRes =
                mvc.perform(
                                get("/api/v1/projects/{projectId}/search", projectId)
                                        .param("q", "QuantumNeedle"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.items", hasSize(4)))
                        .andExpect(
                                jsonPath(
                                        "$.items[*].type",
                                        containsInAnyOrder(
                                                "TURN", "KB_ITEM", "SOT_RECORD", "CHAPTER")))
                        .andReturn();
        String body = searchRes.getResponse().getContentAsString();
        assertFalse(body.contains("soft deleted"));
        assertFalse(body.contains("tombstone label"));
        assertFalse(body.contains("revoked SoT"));
        assertFalse(body.contains("deleting stage turn"));

        // Filter by types
        mvc.perform(
                        get("/api/v1/projects/{projectId}/search", projectId)
                                .param("q", "QuantumNeedle")
                                .param("types", "KB_ITEM,SOT_RECORD"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)));

        // Blank q -> 400; invalid types -> 400
        mvc.perform(get("/api/v1/projects/{projectId}/search", projectId).param("q", "   "))
                .andExpect(status().isBadRequest());
        mvc.perform(
                        get("/api/v1/projects/{projectId}/search", projectId)
                                .param("q", "QuantumNeedle")
                                .param("types", "BOGUS"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void mainReferenceCandidatesIncludesActiveLockedAndMacroForkExcludesDeletingAndSubBranches()
            throws Exception {
        // Stage 1 -> LOCKED_READONLY with 1 chapter, 1 main turn, and 1 sub-branch turn
        jdbc.update(
                "UPDATE contextflow.main_stages SET status = 'LOCKED_READONLY' WHERE id = ?",
                mainStageId);
        UUID chapter1 =
                Pg16TestFixtures.insertChapter(
                        jdbc, projectId, conversationId, mainStageId, 1, "Chapter 1", 1L, 1L);
        UUID branch1 =
                Pg16TestFixtures.insertSubBranch(
                        jdbc, projectId, conversationId, mainStageId, mainTurnId, "Sub 1");
        Pg16TestFixtures.insertTurn(
                jdbc,
                DEMO_USER,
                projectId,
                conversationId,
                mainStageId,
                branch1,
                1L,
                "Sub-branch question",
                "Sub-branch answer");

        // Stage 2 -> ACTIVE child of Stage 1
        UUID stage2 =
                Pg16TestFixtures.insertMainStage(jdbc, projectId, conversationId, 2, "Stage 2");
        jdbc.update(
                "UPDATE contextflow.main_stages SET parent_stage_id = ? WHERE id = ?",
                mainStageId,
                stage2);
        Pg16TestFixtures.insertTurn(
                jdbc, DEMO_USER, projectId, conversationId, stage2, null, 1L, "S2 Q", "S2 A");

        // Stage 3 -> ACTIVE parallel Macro-Fork from Stage 1
        UUID stage3 =
                Pg16TestFixtures.insertMainStage(jdbc, projectId, conversationId, 3, "Macro Fork");
        jdbc.update(
                "UPDATE contextflow.main_stages SET parent_stage_id = ? WHERE id = ?",
                mainStageId,
                stage3);
        Pg16TestFixtures.insertTurn(
                jdbc, DEMO_USER, projectId, conversationId, stage3, null, 1L, "Fork Q", "Fork A");

        // Stage 4 (DELETION_PREPARING) and Stage 5 (DELETING) -> excluded
        UUID stage4 =
                Pg16TestFixtures.insertMainStage(
                        jdbc, projectId, conversationId, 4, "Preparing Delete");
        jdbc.update(
                "UPDATE contextflow.main_stages SET status = 'DELETION_PREPARING' WHERE id = ?",
                stage4);
        UUID stage5 =
                Pg16TestFixtures.insertMainStage(jdbc, projectId, conversationId, 5, "Deleting");
        jdbc.update("UPDATE contextflow.main_stages SET status = 'DELETING' WHERE id = ?", stage5);

        // Other conversation in same project -> excluded
        UUID conv2 = Pg16TestFixtures.insertConversation(jdbc, projectId, "Other Conv");
        Pg16TestFixtures.insertMainStage(jdbc, projectId, conv2, 1, "Other Conv Stage");

        MvcResult res =
                mvc.perform(
                                get(
                                        "/api/v1/projects/{projectId}/conversations/{convId}/main-reference-candidates",
                                        projectId,
                                        conversationId))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.stages", hasSize(3)))
                        .andExpect(jsonPath("$.stages[0].id").value(mainStageId.toString()))
                        .andExpect(jsonPath("$.stages[0].status").value("LOCKED_READONLY"))
                        .andExpect(jsonPath("$.stages[0].chapters", hasSize(1)))
                        .andExpect(
                                jsonPath("$.stages[0].chapters[0].id").value(chapter1.toString()))
                        .andExpect(jsonPath("$.stages[0].turns", hasSize(1)))
                        .andExpect(jsonPath("$.stages[0].turns[0].id").value(mainTurnId.toString()))
                        .andExpect(
                                jsonPath("$.stages[1].parentStageId").value(mainStageId.toString()))
                        .andExpect(
                                jsonPath("$.stages[2].parentStageId").value(mainStageId.toString()))
                        .andReturn();
        assertFalse(res.getResponse().getContentAsString().contains("Sub-branch"));

        // DELETING conversation -> 409 CHAT_SCOPE_LOCKED; missing conversation -> 404
        UUID deletingConv = Pg16TestFixtures.insertConversation(jdbc, projectId, "Deleting Conv");
        jdbc.update(
                "UPDATE contextflow.conversations SET status = 'DELETING' WHERE id = ?",
                deletingConv);
        mvc.perform(
                        get(
                                "/api/v1/projects/{projectId}/conversations/{convId}/main-reference-candidates",
                                projectId,
                                deletingConv))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CHAT_SCOPE_LOCKED"));

        mvc.perform(
                        get(
                                "/api/v1/projects/{projectId}/conversations/{convId}/main-reference-candidates",
                                projectId,
                                UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    @Test
    void dualPaneSourceLoadsAllFiveSourceKindsAndReturns410WithTombstoneForDeletedSources()
            throws Exception {
        // 1. MAIN_TURN
        mvc.perform(
                        get(
                                "/api/v1/projects/{projectId}/sources/{sourceKind}/{sourceId}",
                                projectId,
                                "MAIN_TURN",
                                mainTurnId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sourceKind").value("MAIN_TURN"))
                .andExpect(
                        jsonPath("$.content")
                                .value(
                                        "User: QuantumNeedle user question\nAssistant: QuantumNeedle assistant answer"))
                .andExpect(jsonPath("$.sourceRevision").value("1"))
                .andExpect(jsonPath("$.availabilityStatus").value("AVAILABLE"));

        // 2. SUB_BRANCH_TURN
        UUID branchId =
                Pg16TestFixtures.insertSubBranch(
                        jdbc, projectId, conversationId, mainStageId, mainTurnId, "Sub Branch");
        UUID subTurnId =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        DEMO_USER,
                        projectId,
                        conversationId,
                        mainStageId,
                        branchId,
                        1L,
                        "Sub Q",
                        "Sub A");
        mvc.perform(
                        get(
                                "/api/v1/projects/{projectId}/sources/{sourceKind}/{sourceId}",
                                projectId,
                                "SUB_BRANCH_TURN",
                                subTurnId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subBranchId").value(branchId.toString()))
                .andExpect(jsonPath("$.content").value("User: Sub Q\nAssistant: Sub A"));

        // 3. KB_ITEM (active) + soft-deleted KB_ITEM -> 410
        UUID kbId =
                Pg16TestFixtures.insertKnowledgeItem(
                        jdbc, projectId, "MAIN_TURN", "Live KB", "Live KB body", true);
        mvc.perform(
                        get(
                                "/api/v1/projects/{projectId}/sources/{sourceKind}/{sourceId}",
                                projectId,
                                "KB_ITEM",
                                kbId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Live KB body"))
                .andExpect(jsonPath("$.sourceLinkStatus").value("AVAILABLE"));

        UUID deletedKbId =
                Pg16TestFixtures.insertKnowledgeItem(
                        jdbc, projectId, "MAIN_TURN", "Deleted KB", "Secret deleted KB", false);
        MvcResult deletedKbRes =
                mvc.perform(
                                get(
                                        "/api/v1/projects/{projectId}/sources/{sourceKind}/{sourceId}",
                                        projectId,
                                        "KB_ITEM",
                                        deletedKbId))
                        .andExpect(status().isGone())
                        .andExpect(jsonPath("$.error.code").value("SOURCE_DELETED"))
                        .andReturn();
        assertFalse(deletedKbRes.getResponse().getContentAsString().contains("Secret deleted KB"));

        // 4. SOT_RECORD (ACTIVE & SUPERSEDED -> 200; REVOKED -> 410)
        UUID activeSotId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.sot_decisions (
                    id, project_id, title, scope_description, decision_content, rationale,
                    status, confirmed_by_user_id
                ) VALUES (?, ?, 'Active Auth', 'API', 'Use JWT', 'Stateless', 'ACTIVE', ?)
                """,
                activeSotId,
                projectId,
                DEMO_USER);
        mvc.perform(
                        get(
                                "/api/v1/projects/{projectId}/sources/{sourceKind}/{sourceId}",
                                projectId,
                                "SOT_RECORD",
                                activeSotId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recordStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.title").value("Active Auth"));

        UUID revokedSotId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.sot_decisions (
                    id, project_id, title, scope_description, decision_content, rationale,
                    status, confirmed_by_user_id
                ) VALUES (?, ?, 'Revoked Auth', 'API', 'Secret revoked', 'Old', 'REVOKED', ?)
                """,
                revokedSotId,
                projectId,
                DEMO_USER);
        mvc.perform(
                        get(
                                "/api/v1/projects/{projectId}/sources/{sourceKind}/{sourceId}",
                                projectId,
                                "SOT_RECORD",
                                revokedSotId))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.error.code").value("SOURCE_DELETED"));

        // 5. CHAPTER_SUMMARY (USER_APPROVED)
        UUID chapterId =
                Pg16TestFixtures.insertChapter(
                        jdbc, projectId, conversationId, mainStageId, 1, "Ch 1", 1L, 1L);
        UUID summaryId =
                Pg16TestFixtures.insertChapterSummary(
                        jdbc,
                        projectId,
                        conversationId,
                        mainStageId,
                        chapterId,
                        1,
                        "Approved chapter summary text",
                        "USER_APPROVED",
                        DEMO_USER);
        mvc.perform(
                        get(
                                "/api/v1/projects/{projectId}/sources/{sourceKind}/{sourceId}",
                                projectId,
                                "CHAPTER_SUMMARY",
                                summaryId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chapterId").value(chapterId.toString()))
                .andExpect(jsonPath("$.content").value("Approved chapter summary text"));

        // 6. Deleted MAIN_TURN with tombstone -> 410 SOURCE_DELETED with minimal tombstone details
        UUID tombstonedTurnId = UUID.randomUUID();
        UUID tombstoneId =
                Pg16TestFixtures.insertTombstone(
                        jdbc, projectId, "TURN", tombstonedTurnId, "Deleted Turn 1");
        MvcResult tombRes =
                mvc.perform(
                                get(
                                        "/api/v1/projects/{projectId}/sources/{sourceKind}/{sourceId}",
                                        projectId,
                                        "MAIN_TURN",
                                        tombstonedTurnId))
                        .andExpect(status().isGone())
                        .andExpect(jsonPath("$.error.code").value("SOURCE_DELETED"))
                        .andExpect(
                                jsonPath("$.error.details.tombstoneId")
                                        .value(tombstoneId.toString()))
                        .andExpect(jsonPath("$.error.details.displayLabel").value("Deleted Turn 1"))
                        .andReturn();
        JsonNode tombNode = json.readTree(tombRes.getResponse().getContentAsString());
        assertEquals("TURN", tombNode.path("error").path("details").path("objectType").asText());

        // Cross-project isolation -> 404; invalid sourceKind -> 400
        UUID otherUser = UUID.randomUUID();
        Pg16TestFixtures.ensureUser(jdbc, otherUser, "other-dp@contextflow.local", "Other");
        UUID foreignProject =
                Pg16TestFixtures.insertProject(jdbc, otherUser, "Foreign DP", "ACTIVE");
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
                        "FQ",
                        "FA");
        mvc.perform(
                        get(
                                "/api/v1/projects/{projectId}/sources/{sourceKind}/{sourceId}",
                                projectId,
                                "MAIN_TURN",
                                foreignTurn))
                .andExpect(status().isNotFound());

        mvc.perform(
                        get(
                                "/api/v1/projects/{projectId}/sources/{sourceKind}/{sourceId}",
                                projectId,
                                "INVALID_KIND",
                                mainTurnId))
                .andExpect(status().isBadRequest());
    }
}
