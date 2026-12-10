package com.contextflow.project.deletion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.ai.client.GenerateAiClient;
import com.contextflow.ai.repository.GenerationJob;
import com.contextflow.credential.crypto.EnvelopeCryptoService;
import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.knowledge.port.EmbeddingClient;
import com.contextflow.project.deletion.worker.DeletionCondensationRunner;
import com.contextflow.support.Pg16TestFixtures;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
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
class ScopeDeletionIntegrationTest {
    private static final UUID DEMO_USER = LocalDemoIdentity.USER_ID;

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>(
                    DockerImageName.parse("pgvector/pgvector:0.8.1-pg16")
                            .asCompatibleSubstituteFor("postgres"));

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        properties.add("spring.datasource.username", POSTGRES::getUsername);
        properties.add("spring.datasource.password", POSTGRES::getPassword);
        properties.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        properties.add("spring.flyway.user", POSTGRES::getUsername);
        properties.add("spring.flyway.password", POSTGRES::getPassword);
        properties.add(
                "CF_CREDENTIAL_KEK_V1", () -> Base64.getEncoder().encodeToString(new byte[32]));
    }

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final EnvelopeCryptoService crypto;
    private final DeletionCondensationRunner condensationRunner;

    @MockitoBean private GenerateAiClient generateAiClient;
    @MockitoBean private EmbeddingClient embeddingClient;

    private UUID projectId;
    private UUID generationId;

    @BeforeEach
    void setup() throws Exception {
        jdbc.update("DELETE FROM contextflow.operation_receipts");
        jdbc.update("DELETE FROM contextflow.ai_credentials WHERE owner_scope = 'PLATFORM'");
        jdbc.update("DELETE FROM contextflow.sot_decisions");
        jdbc.update("DELETE FROM contextflow.projects");

        projectId = Pg16TestFixtures.insertProject(jdbc, DEMO_USER, "Scope Deletion", "ACTIVE");
        generationId = Pg16TestFixtures.insertIndexGeneration(jdbc, projectId, "ACTIVE");
        installActivePlatformCredential();
    }

    @Test
    void mainStageDeletionFullLifecycleConfirmKnowledgeAndExecute() throws Exception {
        UUID convId = Pg16TestFixtures.insertConversation(jdbc, projectId, "Main Flow");
        UUID stage1 = insertMainStage(convId, 1, "Stage 1", "LOCKED_READONLY", null, List.of());
        UUID stage2 = insertMainStage(convId, 2, "Stage 2", "ACTIVE", stage1, List.of(stage1));

        UUID epoch1 = insertActiveEpoch(convId, stage1, null);
        UUID turn1 =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        DEMO_USER,
                        projectId,
                        convId,
                        stage1,
                        null,
                        1,
                        "Problem?",
                        "Solution.");
        insertContinuityEntry(convId, epoch1, 1, turn1);
        UUID branch1 =
                Pg16TestFixtures.insertSubBranch(jdbc, projectId, convId, stage1, turn1, "Explore");
        UUID branchEpoch = insertActiveEpoch(convId, stage1, branch1);
        UUID branchTurn =
                Pg16TestFixtures.insertTurn(
                        jdbc, DEMO_USER, projectId, convId, stage1, branch1, 1, "Try X?", "Works.");
        insertContinuityEntry(convId, branchEpoch, 1, branchTurn);

        UUID chapter1 =
                Pg16TestFixtures.insertChapter(jdbc, projectId, convId, stage1, 1, "Ch1", 1L, 1L);
        UUID chapterSummary =
                Pg16TestFixtures.insertChapterSummary(
                        jdbc,
                        projectId,
                        convId,
                        stage1,
                        chapter1,
                        1,
                        "Ch1 summary",
                        "USER_APPROVED",
                        DEMO_USER);

        UUID originalKb = insertOriginalMainTurnKb(convId, stage1, turn1, "Original Main Turn KB");
        insertProviderStepForScope(stage1, "MAIN_STAGE", stage1);
        insertProviderStepForScope(stage1, "TURN", turn1);
        UUID openReq = insertOpenChatRequest(convId, stage1, epoch1);

        UUID stage2Turn =
                Pg16TestFixtures.insertTurn(
                        jdbc, DEMO_USER, projectId, convId, stage2, null, 1, "Follow up", "Answer");
        UUID mainRefTurn = insertTurnMainRef(convId, stage2Turn, "TURN", stage1, null, turn1);
        UUID quoteTurn =
                Pg16TestFixtures.insertTurnQuoteReference(
                        jdbc,
                        projectId,
                        convId,
                        stage2Turn,
                        "MAIN_TURN",
                        turn1,
                        "Quote",
                        false,
                        "AVAILABLE",
                        null);
        UUID quoteSummary =
                Pg16TestFixtures.insertTurnQuoteReference(
                        jdbc,
                        projectId,
                        convId,
                        stage2Turn,
                        "CHAPTER_SUMMARY",
                        chapterSummary,
                        "SumQ",
                        false,
                        "AVAILABLE",
                        null);
        UUID sotId = insertSotDecision("Keep Redis", "Caching");
        UUID sotEvTurn = insertSotEvidence(sotId, "MAIN_TURN", turn1);
        UUID sotEvKb = insertSotEvidence(sotId, "KB_ITEM", originalKb);
        UUID ctxStage =
                Pg16TestFixtures.insertContextBoxItem(
                        jdbc,
                        projectId,
                        convId,
                        "MAIN_STAGE",
                        stage1,
                        "Stage 1 pin",
                        "AVAILABLE",
                        null);
        UUID ctxTurn =
                Pg16TestFixtures.insertContextBoxItem(
                        jdbc, projectId, convId, "TURN", turn1, "Turn 1 pin", "AVAILABLE", null);
        UUID usageCallId = insertUsageRecord(convId, stage1);

        when(generateAiClient.generate(any(), any(), anyString(), anyList()))
                .thenAnswer(inv ->
                        mockSuccess(
                                (GenerationJob) inv.getArgument(0),
                                inv.getArgument(1),
                                "Condensed Stage 1 insight"));

        String startJson =
                mvc.perform(
                                post(
                                        "/api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/deletion-sessions",
                                        projectId,
                                        convId,
                                        stage1))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.targetType").value("MAIN_STAGE"))
                        .andExpect(jsonPath("$.targetId").value(stage1.toString()))
                        .andExpect(jsonPath("$.status").value("PREPARING"))
                        .andExpect(jsonPath("$.canExecute").value(false))
                        .andExpect(jsonPath("$.stages[0].stageStatus").value("PENDING"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);
        UUID sessionId = UUID.fromString(json.readTree(startJson).get("sessionId").asText());

        // Stage 1 is locked in DELETION_PREPARING with previous_status = LOCKED_READONLY; open chat
        // cancelled.
        assertThat(
                        jdbc.queryForObject(
                                "SELECT status || ':' || previous_status FROM contextflow.main_stages WHERE id = ?",
                                String.class,
                                stage1))
                .isEqualTo("DELETION_PREPARING:LOCKED_READONLY");
        assertThat(
                        jdbc.queryForObject(
                                "SELECT status FROM contextflow.ai_requests WHERE id = ?",
                                String.class,
                                openReq))
                .isEqualTo("CANCELLED");

        assertThat(condensationRunner.runNext()).isTrue();

        mvc.perform(
                        get(
                                "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}",
                                projectId,
                                sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PREPARING"))
                .andExpect(jsonPath("$.canExecute").value(false))
                .andExpect(jsonPath("$.stages[0].stageStatus").value("REVIEW_REQUIRED"))
                .andExpect(
                        jsonPath("$.stages[0].draftUnits[0].content")
                                .value("Condensed Stage 1 insight"));

        // Cannot execute before confirming or skipping all stages.
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/execute",
                                        projectId,
                                        sessionId)
                                .header("Idempotency-Key", "exec-early"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CHAT_SCOPE_LOCKED"));

        String confirmBody =
                """
                {"items":[
                  {"title":"Decision Note","content":"Condensed fact A"},
                  {"title":"Constraint Note","content":"Condensed fact B"}
                ]}
                """;
        String confirmResp =
                mvc.perform(
                                post(
                                                "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/confirm-knowledge",
                                                projectId,
                                                sessionId,
                                                stage1)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(confirmBody))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.status").value("READY_FOR_CONFIRM"))
                        .andExpect(jsonPath("$.canExecute").value(true))
                        .andExpect(jsonPath("$.stages[0].stageStatus").value("SAVED"))
                        .andExpect(jsonPath("$.stages[0].savedKnowledgeItemIds.length()").value(2))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);

        JsonNode savedIdsNode =
                json.readTree(confirmResp).get("stages").get(0).get("savedKnowledgeItemIds");
        UUID note1Id = UUID.fromString(savedIdsNode.get(0).asText());
        UUID note2Id = UUID.fromString(savedIdsNode.get(1).asText());

        // Original KB is NOT yet soft-deleted before execute.
        assertThat(
                        jdbc.queryForObject(
                                "SELECT is_active FROM contextflow.knowledge_items WHERE id = ?",
                                Boolean.class,
                                originalKb))
                .isTrue();

        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/execute",
                                        projectId,
                                        sessionId)
                                .header("Idempotency-Key", "exec-stage-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.canExecute").value(false))
                .andExpect(jsonPath("$.finishedAt").isNotEmpty());

        // Original KB soft-deleted, chunks inactive, pending outbox cancelled.
        assertThat(
                        jdbc.queryForObject(
                                "SELECT is_active FROM contextflow.knowledge_items WHERE id = ?",
                                Boolean.class,
                                originalKb))
                .isFalse();
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM contextflow.knowledge_chunks WHERE knowledge_item_id = ? AND is_active = true",
                                Integer.class,
                                originalKb))
                .isZero();
        assertThat(
                        jdbc.queryForObject(
                                "SELECT status FROM contextflow.embedding_outbox WHERE knowledge_item_id = ?",
                                String.class,
                                originalKb))
                .isEqualTo("CANCELLED");

        // Independent condensed notes remain active.
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM contextflow.knowledge_items WHERE id IN (?, ?) AND item_type = 'CONDENSED_CONTEXT_NOTE' AND is_active = true",
                                Integer.class,
                                note1Id,
                                note2Id))
                .isEqualTo(2);

        // Stage 1 tree, continuity, and provider steps are purged; Stage 2 remains with ancestor
        // scrubbed.
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM contextflow.main_stages WHERE id = ?",
                                Integer.class,
                                stage1))
                .isZero();
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM contextflow.continuity_turn_entries WHERE turn_id IN (?, ?)",
                                Integer.class,
                                turn1,
                                branchTurn))
                .isZero();
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM contextflow.ai_job_provider_steps WHERE project_id = ? AND source_scope_id IN (?, ?)",
                                Integer.class,
                                projectId,
                                stage1,
                                turn1))
                .isZero();
        assertThat(
                        jdbc.queryForObject(
                                "SELECT ? = ANY(ancestor_stage_ids) FROM contextflow.main_stages WHERE id = ?",
                                Boolean.class,
                                stage1,
                                stage2))
                .isFalse();

        // Cross-references marked UNAVAILABLE with tombstones.
        assertUnavailableWithTombstone("turn_main_references", "link_status", mainRefTurn);
        assertUnavailableWithTombstone("turn_quote_references", "link_status", quoteTurn);
        assertUnavailableWithTombstone("turn_quote_references", "link_status", quoteSummary);
        assertUnavailableWithTombstone("sot_decision_evidences", "evidence_status", sotEvTurn);
        assertUnavailableWithTombstone("sot_decision_evidences", "evidence_status", sotEvKb);
        assertUnavailableWithTombstone("context_box_items", "link_status", ctxStage);
        assertUnavailableWithTombstone("context_box_items", "link_status", ctxTurn);

        // SoT decisions and ai_usage_records preserved.
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM contextflow.sot_decisions WHERE id = ?",
                                Integer.class,
                                sotId))
                .isEqualTo(1);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM contextflow.ai_usage_records WHERE provider_call_id = ?",
                                Integer.class,
                                usageCallId))
                .isEqualTo(1);

        // Replay execute idempotently; conflict when reusing key for another session.
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/execute",
                                        projectId,
                                        sessionId)
                                .header("Idempotency-Key", "exec-stage-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/execute",
                                        projectId,
                                        UUID.randomUUID())
                                .header("Idempotency-Key", "exec-stage-1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("IDEMPOTENCY_KEY_REUSED"));
    }

    @Test
    void conversationDeletionWithMultiStageRetryAndSkip() throws Exception {
        UUID convId = Pg16TestFixtures.insertConversation(jdbc, projectId, "Multi Stage");
        UUID stage1 = insertMainStage(convId, 1, "Stage 1", "LOCKED_READONLY", null, List.of());
        UUID stage2 = insertMainStage(convId, 2, "Stage 2", "ACTIVE", stage1, List.of(stage1));
        Pg16TestFixtures.insertTurn(
                jdbc, DEMO_USER, projectId, convId, stage1, null, 1, "S1 Q", "S1 A");
        Pg16TestFixtures.insertTurn(
                jdbc, DEMO_USER, projectId, convId, stage2, null, 1, "S2 Q", "S2 A");

        when(generateAiClient.generate(any(), any(), anyString(), anyList()))
                .thenAnswer(inv -> {
                    GenerationJob job = inv.getArgument(0);
                    UUID callId = inv.getArgument(1);
                    if (stage1.equals(job.getTargetId())) {
                        return mockSuccess(job, callId, "Stage 1 summary");
                    }
                    return mockFailure(job, callId, "HARD_QUOTA_BLOCKED");
                });

        String startJson =
                mvc.perform(
                                post(
                                        "/api/v1/projects/{projectId}/conversations/{convId}/deletion-sessions",
                                        projectId,
                                        convId))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.targetType").value("CONVERSATION"))
                        .andExpect(jsonPath("$.status").value("PREPARING"))
                        .andExpect(jsonPath("$.stages.length()").value(2))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);
        UUID sessionId = UUID.fromString(json.readTree(startJson).get("sessionId").asText());

        assertThat(
                        jdbc.queryForObject(
                                "SELECT status FROM contextflow.conversations WHERE id = ?",
                                String.class,
                                convId))
                .isEqualTo("DELETING");

        assertThat(condensationRunner.runNext()).isTrue();
        assertThat(condensationRunner.runNext()).isTrue();

        mvc.perform(
                        get(
                                "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}",
                                projectId,
                                sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stages[0].stageStatus").value("REVIEW_REQUIRED"))
                .andExpect(jsonPath("$.stages[1].stageStatus").value("FAILED"))
                .andExpect(jsonPath("$.stages[1].errorCode").value("PROVIDER_QUOTA_EXHAUSTED"));

        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/confirm-knowledge",
                                        projectId,
                                        sessionId,
                                        stage1)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"items\":[{\"title\":\"S1 Note\",\"content\":\"Kept knowledge\"}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stages[0].stageStatus").value("SAVED"))
                .andExpect(jsonPath("$.canExecute").value(false));

        // Retry failed stage 2 -> re-queues PENDING, run fails again, then skip with
        // acknowledgement.
        mvc.perform(
                        post(
                                "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/retry",
                                projectId,
                                sessionId,
                                stage2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stages[1].stageStatus").value("PENDING"));

        assertThat(condensationRunner.runNext()).isTrue();

        // Skip without acknowledgement rejected.
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/skip",
                                        projectId,
                                        sessionId,
                                        stage2)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"skipWarningAcknowledged\":false}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/skip",
                                        projectId,
                                        sessionId,
                                        stage2)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"skipWarningAcknowledged\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY_FOR_CONFIRM"))
                .andExpect(jsonPath("$.canExecute").value(true))
                .andExpect(jsonPath("$.stages[1].stageStatus").value("SKIPPED"));

        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/execute",
                                        projectId,
                                        sessionId)
                                .header("Idempotency-Key", "exec-conv-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM contextflow.conversations WHERE id = ?",
                                Integer.class,
                                convId))
                .isZero();
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM contextflow.knowledge_items WHERE project_id = ? AND item_type = 'CONDENSED_CONTEXT_NOTE' AND is_active = true",
                                Integer.class,
                                projectId))
                .isEqualTo(1);
    }

    @Test
    void cancelSessionRestoresExactPreviousStatusesAndPreservesSavedKnowledge() throws Exception {
        UUID convId = Pg16TestFixtures.insertConversation(jdbc, projectId, "Cancelable");
        UUID stage1 = insertMainStage(convId, 1, "Stage 1", "LOCKED_READONLY", null, List.of());
        UUID stage2 = insertMainStage(convId, 2, "Stage 2", "ACTIVE", stage1, List.of(stage1));
        UUID turn1 =
                Pg16TestFixtures.insertTurn(
                        jdbc, DEMO_USER, projectId, convId, stage1, null, 1, "Q1", "A1");
        Pg16TestFixtures.insertTurn(
                jdbc, DEMO_USER, projectId, convId, stage2, null, 1, "Q2", "A2");
        UUID originalKb = insertOriginalMainTurnKb(convId, stage1, turn1, "Original stays");

        when(generateAiClient.generate(any(), any(), anyString(), anyList()))
                .thenAnswer(inv ->
                        mockSuccess(
                                (GenerationJob) inv.getArgument(0),
                                inv.getArgument(1),
                                "Saved before cancel"));

        String startJson =
                mvc.perform(
                                post(
                                        "/api/v1/projects/{projectId}/conversations/{convId}/deletion-sessions",
                                        projectId,
                                        convId))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);
        UUID sessionId = UUID.fromString(json.readTree(startJson).get("sessionId").asText());

        // Condense only Stage 1, confirm it; leave Stage 2 PENDING.
        assertThat(condensationRunner.runNext()).isTrue();
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/confirm-knowledge",
                                        projectId,
                                        sessionId,
                                        stage1)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"items\":[{\"title\":\"Kept Note\",\"content\":\"Preserved after cancel\"}]}"))
                .andExpect(status().isOk());

        mvc.perform(
                        post(
                                "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/cancel",
                                projectId,
                                sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.finishedAt").isNotEmpty());

        assertThat(
                        jdbc.queryForObject(
                                "SELECT status FROM contextflow.conversations WHERE id = ?",
                                String.class,
                                convId))
                .isEqualTo("ACTIVE");
        assertThat(
                        jdbc.queryForObject(
                                "SELECT status || ':' || coalesce(previous_status, 'NULL') FROM contextflow.main_stages WHERE id = ?",
                                String.class,
                                stage1))
                .isEqualTo("LOCKED_READONLY:NULL");
        assertThat(
                        jdbc.queryForObject(
                                "SELECT status || ':' || coalesce(previous_status, 'NULL') FROM contextflow.main_stages WHERE id = ?",
                                String.class,
                                stage2))
                .isEqualTo("ACTIVE:NULL");
        assertThat(
                        jdbc.queryForObject(
                                "SELECT is_active FROM contextflow.knowledge_items WHERE id = ?",
                                Boolean.class,
                                originalKb))
                .isTrue();
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM contextflow.knowledge_items WHERE project_id = ? AND item_type = 'CONDENSED_CONTEXT_NOTE' AND is_active = true",
                                Integer.class,
                                projectId))
                .isEqualTo(1);
    }

    @Test
    void platformKeyUnavailableAllowsSkipAndExecute() throws Exception {
        jdbc.update("DELETE FROM contextflow.ai_credentials WHERE owner_scope = 'PLATFORM'");
        UUID convId = Pg16TestFixtures.insertConversation(jdbc, projectId, "No Key");
        UUID stage1 = insertMainStage(convId, 1, "Stage 1", "ACTIVE", null, List.of());
        Pg16TestFixtures.insertTurn(
                jdbc, DEMO_USER, projectId, convId, stage1, null, 1, "Question", "Answer");

        String startJson =
                mvc.perform(
                                post(
                                        "/api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/deletion-sessions",
                                        projectId,
                                        convId,
                                        stage1))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.stages[0].stageStatus").value("FAILED"))
                        .andExpect(
                                jsonPath("$.stages[0].errorCode")
                                        .value("PLATFORM_CREDENTIAL_UNAVAILABLE"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);
        UUID sessionId = UUID.fromString(json.readTree(startJson).get("sessionId").asText());

        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/skip",
                                        projectId,
                                        sessionId,
                                        stage1)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"skipWarningAcknowledged\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY_FOR_CONFIRM"))
                .andExpect(jsonPath("$.canExecute").value(true));

        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/execute",
                                        projectId,
                                        sessionId)
                                .header("Idempotency-Key", "exec-skip-no-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM contextflow.main_stages WHERE id = ?",
                                Integer.class,
                                stage1))
                .isZero();
    }

    private void installActivePlatformCredential() throws Exception {
        UUID credId = UUID.randomUUID();
        var sealed = crypto.encrypt(null, credId, "AIzaSy-platform-paid-test");
        jdbc.update(
                """
                INSERT INTO contextflow.ai_credentials (
                    id, owner_scope, owner_user_id, credential_version, status, masked_label,
                    encrypted_secret, wrapped_dek, kek_version, declared_tier, verified_at
                ) VALUES (?, 'PLATFORM', NULL, 1, 'ACTIVE', '****-plat', ?, ?, ?, 'PAID', now())
                """,
                credId,
                sealed.getEncryptedSecret(),
                sealed.getWrappedDek(),
                sealed.getKekVersion());
    }

    private UUID insertMainStage(
            UUID convId,
            int order,
            String title,
            String status,
            UUID parentId,
            List<UUID> ancestors) {
        UUID stageId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.main_stages (
                    id, project_id, conversation_id, parent_stage_id, ancestor_stage_ids,
                    stage_order, title, status
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                stageId,
                projectId,
                convId,
                parentId,
                ancestors.toArray(UUID[]::new),
                order,
                title,
                status);
        return stageId;
    }

    private UUID insertActiveEpoch(UUID convId, UUID stageId, UUID branchId) throws Exception {
        UUID epochId = UUID.randomUUID();
        byte[] compatKey =
                MessageDigest.getInstance("SHA-256")
                        .digest("compat".getBytes(StandardCharsets.UTF_8));
        jdbc.update(
                """
                INSERT INTO contextflow.continuity_epochs (
                    id, project_id, conversation_id, main_stage_id, sub_branch_id,
                    route_kind, route_id, epoch_no, status, provider, api_interface, model, compatibility_key
                ) VALUES (?, ?, ?, ?, ?, ?, ?, 1, 'ACTIVE', 'GEMINI', 'INTERACTIONS', 'gemini-3.8-flash', ?)
                """,
                epochId,
                projectId,
                convId,
                stageId,
                branchId,
                branchId == null ? "MAIN" : "SUB_BRANCH",
                branchId == null ? stageId : branchId,
                compatKey);
        return epochId;
    }

    private void insertContinuityEntry(UUID convId, UUID epochId, long ordinal, UUID turnId) {
        jdbc.update(
                """
                INSERT INTO contextflow.continuity_turn_entries (
                    project_id, conversation_id, epoch_id, ordinal, turn_id, native_output_steps
                ) VALUES (?, ?, ?, ?, ?, '[{"type":"text","text":"ok"}]'::json)
                """,
                projectId,
                convId,
                epochId,
                ordinal,
                turnId);
    }

    private UUID insertOriginalMainTurnKb(UUID convId, UUID stageId, UUID turnId, String content) {
        UUID kbId = UUID.randomUUID();
        UUID chunkId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.knowledge_items (
                    id, project_id, item_type, source_conversation_id, source_stage_id,
                    source_turn_id, title, content, is_active
                ) VALUES (?, ?, 'MAIN_TURN', ?, ?, ?, 'Main turn', ?, true)
                """,
                kbId,
                projectId,
                convId,
                stageId,
                turnId,
                content);
        jdbc.update(
                """
                INSERT INTO contextflow.knowledge_chunks (
                    id, project_id, knowledge_item_id, index_generation_id, source_stage_id,
                    source_type, source_revision, chunk_index, content, search_text, is_active
                ) VALUES (?, ?, ?, ?, ?, 'MAIN_TURN', 1, 0, ?, ?, true)
                """,
                chunkId,
                projectId,
                kbId,
                generationId,
                stageId,
                content,
                content);
        jdbc.update(
                """
                INSERT INTO contextflow.embedding_outbox (
                    id, project_id, knowledge_item_id, chunk_id, index_generation_id,
                    source_revision, idempotency_key, status
                ) VALUES (?, ?, ?, ?, ?, 1, ?, 'PENDING')
                """,
                UUID.randomUUID(),
                projectId,
                kbId,
                chunkId,
                generationId,
                "outbox-" + kbId);
        return kbId;
    }

    private void insertProviderStepForScope(UUID targetStageId, String scopeType, UUID scopeId) {
        UUID jobId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.ai_jobs (
                    id, project_id, initiated_by_user_id, correlation_id, job_type,
                    target_scope_type, target_scope_id, status
                ) VALUES (?, ?, ?, ?, 'CHAPTER_TOPIC_DETECTION', 'MAIN_STAGE', ?, 'COMPLETED')
                """,
                jobId,
                projectId,
                DEMO_USER,
                UUID.randomUUID(),
                targetStageId);
        jdbc.update(
                """
                INSERT INTO contextflow.ai_job_provider_steps (
                    id, project_id, job_id, source_scope_type, source_scope_id, native_output_steps
                ) VALUES (?, ?, ?, ?, ?, '[{"type":"text","text":"step"}]'::json)
                """,
                UUID.randomUUID(),
                projectId,
                jobId,
                scopeType,
                scopeId);
    }

    private UUID insertOpenChatRequest(UUID convId, UUID stageId, UUID epochId) throws Exception {
        UUID requestId = UUID.randomUUID();
        byte[] hash =
                MessageDigest.getInstance("SHA-256")
                        .digest(requestId.toString().getBytes(StandardCharsets.UTF_8));
        jdbc.update(
                """
                INSERT INTO contextflow.ai_requests (
                    id, user_id, project_id, conversation_id, main_stage_id,
                    route_kind, route_id, epoch_id, idempotency_key, payload_hash,
                    correlation_id, status, queued_input, last_event_id
                ) VALUES (?, ?, ?, ?, ?, 'MAIN', ?, ?, ?, ?, ?, 'ACCEPTED', '{}'::jsonb, 1)
                """,
                requestId,
                DEMO_USER,
                projectId,
                convId,
                stageId,
                stageId,
                epochId,
                "stage-open-" + requestId,
                hash,
                UUID.randomUUID());
        return requestId;
    }

    private UUID insertTurnMainRef(
            UUID convId,
            UUID turnId,
            String granularity,
            UUID targetStageId,
            UUID chapterId,
            UUID targetTurnId) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.turn_main_references (
                    id, project_id, conversation_id, turn_id, granularity,
                    target_stage_id, target_chapter_id, target_turn_id, display_label
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'Ref')
                """,
                id,
                projectId,
                convId,
                turnId,
                granularity,
                targetStageId,
                chapterId,
                targetTurnId);
        return id;
    }

    private UUID insertSotDecision(String title, String scopeDesc) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.sot_decisions (
                    id, project_id, title, scope_description, decision_content, confirmed_by_user_id
                ) VALUES (?, ?, ?, ?, 'Decision body', ?)
                """,
                id,
                projectId,
                title,
                scopeDesc,
                DEMO_USER);
        return id;
    }

    private UUID insertSotEvidence(UUID decisionId, String kind, UUID sourceId) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.sot_decision_evidences (
                    id, project_id, decision_id, evidence_kind, evidence_source_id, display_label
                ) VALUES (?, ?, ?, ?, ?, 'Evidence')
                """,
                id,
                projectId,
                decisionId,
                kind,
                sourceId);
        return id;
    }

    private UUID insertUsageRecord(UUID convId, UUID stageId) {
        UUID callId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.ai_usage_records (
                    provider_call_id, correlation_id, contextflow_user_id, contextflow_project_id,
                    source_conversation_id, task_type, provider, api_interface, model,
                    credential_id, credential_version, owner_scope, credential_tier,
                    attempt_number, occurred_at, completed_at, execution_status, usage_status
                ) VALUES (?, ?, ?, ?, ?, 'CHAT_MAIN', 'GEMINI', 'INTERACTIONS', 'gemini-3.8-flash',
                          ?, 1, 'USER', 'PAID', 1, now(), now(), 'COMPLETED', 'AVAILABLE')
                """,
                callId,
                UUID.randomUUID(),
                DEMO_USER,
                projectId,
                convId,
                stageId);
        return callId;
    }

    private ObjectNode mockSuccess(GenerationJob job, UUID callId, String summary) {
        ObjectNode root = json.createObjectNode();
        root.put("correlation_id", job.getCorrelationId().toString());
        root.put("provider_call_id", callId.toString());
        root.put("dispatched", true);
        root.put("model", "gemini-3.8-flash");
        root.put("usage_status", "AVAILABLE");
        root.set("parsed_json", json.createObjectNode().put("summary", summary));
        root.set(
                "native_output_steps",
                json.createArrayNode()
                        .add(json.createObjectNode().put("type", "text").put("text", summary)));
        root.set(
                "usage",
                json.createObjectNode()
                        .put("input_tokens", 120)
                        .put("output_tokens", 40)
                        .put("total_tokens", 160)
                        .put("cached_tokens", 0)
                        .put("reasoning_tokens", 0));
        return root;
    }

    private ObjectNode mockFailure(GenerationJob job, UUID callId, String errorCategory) {
        return json.createObjectNode()
                .put("correlation_id", job.getCorrelationId().toString())
                .put("provider_call_id", callId.toString())
                .put("dispatched", false)
                .put("error_category", errorCategory);
    }

    private void assertUnavailableWithTombstone(String table, String statusColumn, UUID id) {
        String result =
                jdbc.queryForObject(
                        "SELECT "
                                + statusColumn
                                + " || ':' || (tombstone_id IS NOT NULL)::text FROM contextflow."
                                + table
                                + " WHERE id = ?",
                        String.class,
                        id);
        assertThat(result).isEqualTo("UNAVAILABLE:true");
    }
}
