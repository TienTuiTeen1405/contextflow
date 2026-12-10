package com.contextflow.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.ai.client.AiStreamClient;
import com.contextflow.ai.client.AiStreamClient.AiStreamListener;
import com.contextflow.ai.client.InternalStreamInput;
import com.contextflow.ai.client.InternalStreamOutcome;
import com.contextflow.ai.client.InternalStreamPayloads.InternalUsagePayload;
import com.contextflow.ai.client.InternalStreamPayloads.ProviderDispatchedPayload;
import com.contextflow.ai.service.ChatBackgroundWorker;
import com.contextflow.common.idempotency.OperationReceiptService;
import com.contextflow.credential.crypto.EnvelopeCryptoService;
import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.knowledge.port.EmbeddingClient;
import com.contextflow.support.Pg16TestFixtures;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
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
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(
        properties = {
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties",
            "contextflow.ai.worker.scheduling-enabled=false",
            "contextflow.knowledge.outbox.scheduling-enabled=false"
        })
@AutoConfigureMockMvc
@ActiveProfiles("local-demo")
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class ExplicitReferencesChatIntegrationTest {

    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>(
                    DockerImageName.parse("pgvector/pgvector:0.8.1-pg16")
                            .asCompatibleSubstituteFor("postgres"));

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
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
    private final ObjectMapper json;
    private final JdbcTemplate jdbc;
    private final EnvelopeCryptoService crypto;
    private final ChatBackgroundWorker chatWorker;

    @MockitoBean private AiStreamClient aiStreamClient;
    @MockitoBean private EmbeddingClient embeddingClient;

    @BeforeEach
    void setup() throws GeneralSecurityException {
        jdbc.update("DELETE FROM contextflow.ai_usage_records");
        jdbc.update("DELETE FROM contextflow.ai_execution_audits");
        jdbc.update("DELETE FROM contextflow.user_usage_counters");
        jdbc.update("DELETE FROM contextflow.operation_receipts");
        jdbc.update("DELETE FROM contextflow.ai_credentials");
        jdbc.update("DELETE FROM contextflow.projects");

        Pg16TestFixtures.ensureUser(
                jdbc, LocalDemoIdentity.USER_ID, LocalDemoIdentity.EMAIL, "Demo User");

        UUID userCredId = UUID.randomUUID();
        var userSealed = crypto.encrypt(LocalDemoIdentity.USER_ID, userCredId, "test-user-key");
        jdbc.update(
                """
                INSERT INTO contextflow.ai_credentials (
                    id, owner_scope, owner_user_id, credential_version, status, masked_label,
                    encrypted_secret, wrapped_dek, kek_version, declared_tier, verified_at
                ) VALUES (?, 'USER', ?, 1, 'ACTIVE', '****-user', ?, ?, ?, 'PAID', now())
                """,
                userCredId,
                LocalDemoIdentity.USER_ID,
                userSealed.getEncryptedSecret(),
                userSealed.getWrappedDek(),
                userSealed.getKekVersion());
    }

    @Test
    void chatWithMainRefAndSubBranchQuotePersistsLinksAndExcludesSubBranchQuoteFromAutoKb()
            throws Exception {
        UUID projectId =
                Pg16TestFixtures.insertProject(
                        jdbc, LocalDemoIdentity.USER_ID, "Explicit Refs E2E", "ACTIVE");
        Pg16TestFixtures.insertIndexGeneration(jdbc, projectId, "ACTIVE");
        UUID conversationId = Pg16TestFixtures.insertConversation(jdbc, projectId, "Architecture");
        UUID stage1 =
                Pg16TestFixtures.insertMainStage(jdbc, projectId, conversationId, 1, "Stage 1");
        UUID mainTurn1 =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        LocalDemoIdentity.USER_ID,
                        projectId,
                        conversationId,
                        stage1,
                        null,
                        1L,
                        "Select DB",
                        "PostgreSQL 16 with pgvector is our database.");
        UUID branchId =
                Pg16TestFixtures.insertSubBranch(
                        jdbc, projectId, conversationId, stage1, mainTurn1, "Scratchpad");
        UUID subBranchTurn1 =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        LocalDemoIdentity.USER_ID,
                        projectId,
                        conversationId,
                        stage1,
                        branchId,
                        1L,
                        "Secret test",
                        "Secret scratchpad token: SUB_BRANCH_SECRET_XYZ.");
        UUID stage2 =
                Pg16TestFixtures.insertMainStage(jdbc, projectId, conversationId, 2, "Stage 2");

        String mainDualPaneContent =
                json.readTree(
                                mvc.perform(
                                                get(
                                                        "/api/v1/projects/{projectId}/sources/MAIN_TURN/{sourceId}",
                                                        projectId,
                                                        mainTurn1))
                                        .andExpect(status().isOk())
                                        .andReturn()
                                        .getResponse()
                                        .getContentAsString())
                        .path("content")
                        .asText();
        String subDualPaneContent =
                json.readTree(
                                mvc.perform(
                                                get(
                                                        "/api/v1/projects/{projectId}/sources/SUB_BRANCH_TURN/{sourceId}",
                                                        projectId,
                                                        subBranchTurn1))
                                        .andExpect(status().isOk())
                                        .andReturn()
                                        .getResponse()
                                        .getContentAsString())
                        .path("content")
                        .asText();

        String mainSnap = "PostgreSQL 16 with pgvector";
        int mainStart = mainDualPaneContent.indexOf(mainSnap);
        int mainEnd = mainStart + mainSnap.length();

        String subSnap =
                "User: Secret test\nAssistant: Secret scratchpad token: SUB_BRANCH_SECRET_XYZ";
        int subStart = 0;
        int subEnd = subSnap.length();
        assertThat(subDualPaneContent).startsWith(subSnap);

        Map<String, Object> q1 =
                Map.of(
                        "quoteRefId",
                        "q1",
                        "sourceKind",
                        "MAIN_TURN",
                        "sourceId",
                        mainTurn1,
                        "sourceRevision",
                        "1",
                        "locator",
                        Map.of(
                                "charStart",
                                mainStart,
                                "charEnd",
                                mainEnd,
                                "prefixAnchor",
                                "Assistant: ",
                                "suffixAnchor",
                                " is our"),
                        "contentHashSha256Hex",
                        OperationReceiptService.sha256HexLfNormalized(mainSnap),
                        "snapshotText",
                        mainSnap);

        String subQuoteRefUuid = UUID.randomUUID().toString();
        Map<String, Object> q2 =
                Map.of(
                        "quoteRefId",
                        subQuoteRefUuid,
                        "sourceKind",
                        "SUB_BRANCH_TURN",
                        "sourceId",
                        subBranchTurn1,
                        "sourceRevision",
                        "1",
                        "locator",
                        Map.of(
                                "charStart",
                                subStart,
                                "charEnd",
                                subEnd,
                                "prefixAnchor",
                                "",
                                "suffixAnchor",
                                "."),
                        "contentHashSha256Hex",
                        OperationReceiptService.sha256HexLfNormalized(subSnap),
                        "snapshotText",
                        subSnap);

        AtomicReference<InternalStreamInput> capturedStreamInput = new AtomicReference<>();
        doAnswer(
                        inv -> {
                            InternalStreamInput input = inv.getArgument(1);
                            capturedStreamInput.set(input);
                            AiStreamListener listener = inv.getArgument(3);
                            String reply = "Verified PostgreSQL 16 architecture.";
                            listener.onDispatched(
                                    new ProviderDispatchedPayload(
                                            input.getCorrelationId(),
                                            input.getProviderCallId(),
                                            Instant.now(),
                                            "prov-exp-1"));
                            listener.onDelta(reply);
                            return InternalStreamOutcome.builder()
                                    .completed(true)
                                    .dispatched(true)
                                    .occurredAt(Instant.now())
                                    .completedAt(Instant.now())
                                    .providerRequestId("prov-exp-1")
                                    .assistantText(reply)
                                    .nativeOutputSteps(
                                            List.of(Map.of("role", "model", "text", reply)))
                                    .finishReason("STOP")
                                    .usageStatus("AVAILABLE")
                                    .usage(new InternalUsagePayload(140L, 40L, 180L, 0L, 0L))
                                    .build();
                        })
                .when(aiStreamClient)
                .streamChat(any(), any(), anyString(), any());

        var chatAccepted =
                mvc.perform(
                                post("/api/v1/ai/chat-requests")
                                        .header("Idempotency-Key", UUID.randomUUID().toString())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                json.writeValueAsBytes(
                                                        Map.of(
                                                                "projectId",
                                                                projectId,
                                                                "conversationId",
                                                                conversationId,
                                                                "mainStageId",
                                                                stage2,
                                                                "userContentBlocks",
                                                                List.of(
                                                                        Map.of(
                                                                                "type",
                                                                                "QUOTE_REF",
                                                                                "quoteRefId",
                                                                                "q1"),
                                                                        Map.of(
                                                                                "type",
                                                                                "QUOTE_REF",
                                                                                "quoteRefId",
                                                                                subQuoteRefUuid),
                                                                        Map.of(
                                                                                "type",
                                                                                "TEXT",
                                                                                "text",
                                                                                "Confirm DB choice.")),
                                                                "quotes",
                                                                List.of(q1, q2),
                                                                "mainReferences",
                                                                List.of(
                                                                        Map.of(
                                                                                "granularity",
                                                                                "STAGE",
                                                                                "targetStageId",
                                                                                stage1),
                                                                        Map.of(
                                                                                "granularity",
                                                                                "TURN",
                                                                                "targetStageId",
                                                                                stage1,
                                                                                "targetTurnId",
                                                                                mainTurn1))))))
                        .andExpect(status().isAccepted())
                        .andReturn();
        UUID requestId =
                UUID.fromString(
                        json.readTree(chatAccepted.getResponse().getContentAsByteArray())
                                .required("requestId")
                                .asText());

        assertThat(chatWorker.processSpecificAccepted(requestId)).isTrue();

        InternalStreamInput streamInput = capturedStreamInput.get();
        assertThat(streamInput).isNotNull();
        var promptEnvelope = streamInput.getPrompt();
        var explicitRefIds =
                promptEnvelope.getKnowledgeAndEvidence().getExplicitReferences().stream()
                        .map(ref -> ref.getId())
                        .toList();
        assertThat(explicitRefIds)
                .isNotEmpty()
                .allSatisfy(id -> assertThat(isParsableUuid(id)).isFalse());
        var promptQuoteRefIds =
                promptEnvelope.getCurrentUserRequest().getContentBlocks().stream()
                        .filter(b -> "QUOTE_REF".equals(b.getType()))
                        .map(b -> b.getQuoteRefId())
                        .toList();
        assertThat(promptQuoteRefIds)
                .hasSize(2)
                .allSatisfy(id -> assertThat(isParsableUuid(id)).isFalse())
                .allSatisfy(id -> assertThat(explicitRefIds).contains(id));

        var statusRes =
                mvc.perform(get("/api/v1/ai/requests/{requestId}", requestId))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.status").value("COMPLETED"))
                        .andReturn();
        UUID createdTurnId =
                UUID.fromString(
                        json.readTree(statusRes.getResponse().getContentAsByteArray())
                                .required("turnId")
                                .asText());

        List<Map<String, Object>> quoteRows =
                jdbc.queryForList(
                        """
                        SELECT source_kind, exclude_from_auto_kb, link_status
                        FROM contextflow.turn_quote_references
                        WHERE project_id = ? AND turn_id = ?
                        ORDER BY source_kind ASC
                        """,
                        projectId,
                        createdTurnId);
        assertThat(quoteRows).hasSize(2);
        assertThat(quoteRows.get(0))
                .containsEntry("source_kind", "MAIN_TURN")
                .containsEntry("exclude_from_auto_kb", false)
                .containsEntry("link_status", "AVAILABLE");
        assertThat(quoteRows.get(1))
                .containsEntry("source_kind", "SUB_BRANCH_TURN")
                .containsEntry("exclude_from_auto_kb", true)
                .containsEntry("link_status", "AVAILABLE");

        List<Map<String, Object>> mainRefRows =
                jdbc.queryForList(
                        """
                        SELECT granularity, link_status
                        FROM contextflow.turn_main_references
                        WHERE project_id = ? AND turn_id = ?
                        ORDER BY granularity ASC
                        """,
                        projectId,
                        createdTurnId);
        assertThat(mainRefRows).hasSize(2);
        assertThat(mainRefRows.get(0))
                .containsEntry("granularity", "STAGE")
                .containsEntry("link_status", "AVAILABLE");
        assertThat(mainRefRows.get(1))
                .containsEntry("granularity", "TURN")
                .containsEntry("link_status", "AVAILABLE");

        String kbContent =
                jdbc.queryForObject(
                        """
                        SELECT content FROM contextflow.knowledge_items
                        WHERE project_id = ? AND source_turn_id = ? AND is_active = true
                        """,
                        String.class,
                        projectId,
                        createdTurnId);
        assertThat(kbContent).contains("Verified PostgreSQL 16 architecture.");
        assertThat(kbContent).doesNotContain("SUB_BRANCH_SECRET_XYZ");
    }

    @Test
    void rejectsTamperedQuoteHashStaleRevisionCrossProjectAndUndeclaredQuoteRefWith422()
            throws Exception {
        UUID projectA =
                Pg16TestFixtures.insertProject(
                        jdbc, LocalDemoIdentity.USER_ID, "Project A", "ACTIVE");
        UUID convA = Pg16TestFixtures.insertConversation(jdbc, projectA, "Conv A");
        UUID stageA = Pg16TestFixtures.insertMainStage(jdbc, projectA, convA, 1, "Stage A");
        UUID turnA =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        LocalDemoIdentity.USER_ID,
                        projectA,
                        convA,
                        stageA,
                        null,
                        1L,
                        "Q",
                        "PostgreSQL 16");

        UUID projectB =
                Pg16TestFixtures.insertProject(
                        jdbc, LocalDemoIdentity.USER_ID, "Project B", "ACTIVE");
        UUID convB = Pg16TestFixtures.insertConversation(jdbc, projectB, "Conv B");
        UUID stageB = Pg16TestFixtures.insertMainStage(jdbc, projectB, convB, 1, "Stage B");

        String snap = "PostgreSQL 16";
        String validHash = OperationReceiptService.sha256HexLfNormalized(snap);

        mvc.perform(
                        post("/api/v1/ai/chat-requests")
                                .header("Idempotency-Key", UUID.randomUUID().toString())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "projectId",
                                                        projectA,
                                                        "conversationId",
                                                        convA,
                                                        "mainStageId",
                                                        stageA,
                                                        "userContentBlocks",
                                                        List.of(
                                                                Map.of(
                                                                        "type",
                                                                        "TEXT",
                                                                        "text",
                                                                        "Bad hash")),
                                                        "quotes",
                                                        List.of(
                                                                Map.of(
                                                                        "quoteRefId",
                                                                        "q1",
                                                                        "sourceKind",
                                                                        "MAIN_TURN",
                                                                        "sourceId",
                                                                        turnA,
                                                                        "sourceRevision",
                                                                        "1",
                                                                        "locator",
                                                                        Map.of(
                                                                                "charStart",
                                                                                19,
                                                                                "charEnd",
                                                                                32,
                                                                                "prefixAnchor",
                                                                                "",
                                                                                "suffixAnchor",
                                                                                ""),
                                                                        "contentHashSha256Hex",
                                                                        "0".repeat(64),
                                                                        "snapshotText",
                                                                        snap))))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("INVALID_EXPLICIT_REFERENCE"));

        mvc.perform(
                        post("/api/v1/ai/chat-requests")
                                .header("Idempotency-Key", UUID.randomUUID().toString())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "projectId",
                                                        projectA,
                                                        "conversationId",
                                                        convA,
                                                        "mainStageId",
                                                        stageA,
                                                        "userContentBlocks",
                                                        List.of(
                                                                Map.of(
                                                                        "type",
                                                                        "TEXT",
                                                                        "text",
                                                                        "Stale revision")),
                                                        "quotes",
                                                        List.of(
                                                                Map.of(
                                                                        "quoteRefId",
                                                                        "q1",
                                                                        "sourceKind",
                                                                        "MAIN_TURN",
                                                                        "sourceId",
                                                                        turnA,
                                                                        "sourceRevision",
                                                                        "999",
                                                                        "locator",
                                                                        Map.of(
                                                                                "charStart",
                                                                                19,
                                                                                "charEnd",
                                                                                32,
                                                                                "prefixAnchor",
                                                                                "",
                                                                                "suffixAnchor",
                                                                                ""),
                                                                        "contentHashSha256Hex",
                                                                        validHash,
                                                                        "snapshotText",
                                                                        snap))))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("INVALID_EXPLICIT_REFERENCE"));

        mvc.perform(
                        post("/api/v1/ai/chat-requests")
                                .header("Idempotency-Key", UUID.randomUUID().toString())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "projectId",
                                                        projectA,
                                                        "conversationId",
                                                        convA,
                                                        "mainStageId",
                                                        stageA,
                                                        "userContentBlocks",
                                                        List.of(
                                                                Map.of(
                                                                        "type",
                                                                        "TEXT",
                                                                        "text",
                                                                        "Cross project")),
                                                        "mainReferences",
                                                        List.of(
                                                                Map.of(
                                                                        "granularity",
                                                                        "STAGE",
                                                                        "targetStageId",
                                                                        stageB))))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("INVALID_EXPLICIT_REFERENCE"));

        mvc.perform(
                        post("/api/v1/ai/chat-requests")
                                .header("Idempotency-Key", UUID.randomUUID().toString())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "projectId",
                                                        projectA,
                                                        "conversationId",
                                                        convA,
                                                        "mainStageId",
                                                        stageA,
                                                        "userContentBlocks",
                                                        List.of(
                                                                Map.of(
                                                                        "type",
                                                                        "QUOTE_REF",
                                                                        "quoteRefId",
                                                                        "missing_q"))))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("INVALID_EXPLICIT_REFERENCE"));
    }

    private static boolean isParsableUuid(String value) {
        try {
            UUID.fromString(value);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
