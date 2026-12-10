package com.contextflow.ai;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.ai.client.AiStreamClient;
import com.contextflow.ai.client.AiStreamClient.AiStreamListener;
import com.contextflow.ai.client.InternalStreamInput;
import com.contextflow.ai.client.InternalStreamOutcome;
import com.contextflow.ai.client.InternalStreamPayloads.InternalUsagePayload;
import com.contextflow.ai.client.InternalStreamPayloads.ProviderDispatchedPayload;
import com.contextflow.ai.repository.AiRequestEventRecord;
import com.contextflow.ai.repository.AiRequestEventRepository;
import com.contextflow.ai.service.ChatBackgroundWorker;
import com.contextflow.ai.service.ContinuityEpochBootstrap;
import com.contextflow.ai.service.SseEventBroadcaster;
import com.contextflow.credential.crypto.EnvelopeCryptoService;
import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.knowledge.client.EmbeddingClientException;
import com.contextflow.knowledge.dto.EmbeddingBatchResponse;
import com.contextflow.knowledge.dto.ProviderErrorCategory;
import com.contextflow.knowledge.port.EmbeddingClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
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
class ChatWorkerHappyPathIntegrationTest {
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
        properties.add(
                "CF_CREDENTIAL_KEK_V1",
                () -> java.util.Base64.getEncoder().encodeToString(new byte[32]));
    }

    private final MockMvc mvc;
    private final ObjectMapper json;
    private final JdbcTemplate jdbc;
    private final ContinuityEpochBootstrap epochBootstrap;
    private final EnvelopeCryptoService crypto;
    private final ChatBackgroundWorker worker;
    private final AiRequestEventRepository eventRepository;
    private final SseEventBroadcaster broadcaster;

    @MockitoBean private AiStreamClient aiStreamClient;
    @MockitoBean private EmbeddingClient embeddingClient;

    private UUID projectId;
    private UUID convId;
    private UUID stageId;
    private UUID epochId;
    private UUID priorReqId;
    private UUID priorTurnId;

    @BeforeEach
    void setup() throws Exception {
        jdbc.update("DELETE FROM contextflow.operation_receipts");
        jdbc.update("DELETE FROM contextflow.ai_credentials");
        jdbc.update("DELETE FROM contextflow.projects");

        projectId = UUID.randomUUID();
        convId = UUID.randomUUID();
        stageId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.projects (id, owner_user_id, name) VALUES (?, ?, 'WorkerProj')",
                projectId,
                DEMO_USER);
        jdbc.update(
                "INSERT INTO contextflow.conversations (id, project_id, title) VALUES (?, ?, 'WorkerConv')",
                convId,
                projectId);
        jdbc.update(
                "INSERT INTO contextflow.main_stages (id, project_id, conversation_id, stage_order, title) VALUES (?, ?, ?, 1, 'Main 1')",
                stageId,
                projectId,
                convId);
        epochId = epochBootstrap.initializeForMainStage(projectId, convId, stageId);

        // Seed active index generation for hybrid retrieval
        jdbc.update(
                """
                INSERT INTO contextflow.index_generations (
                    id, project_id, embedding_model, output_dimensionality, status, activated_at
                )
                VALUES (?, ?, 'gemini-embedding-001', 1536, 'ACTIVE', now())
                """,
                UUID.randomUUID(),
                projectId);

        // Seed a committed prior Main Turn so dual-anchor quote + Main reference resolve cleanly
        priorReqId = UUID.randomUUID();
        priorTurnId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.ai_requests (
                    id, user_id, project_id, conversation_id, main_stage_id, epoch_id,
                    idempotency_key, payload_hash, correlation_id, status, finished_at
                )
                VALUES (?, ?, ?, ?, ?, ?, 'seed-prev', decode(repeat('ab', 32), 'hex'), ?, 'COMPLETED', now())
                """,
                priorReqId,
                DEMO_USER,
                projectId,
                convId,
                stageId,
                epochId,
                UUID.randomUUID());
        jdbc.update(
                """
                INSERT INTO contextflow.turns (
                    id, project_id, conversation_id, main_stage_id, request_id, sequence_no,
                    source_revision, user_content_blocks, assistant_text
                )
                VALUES (?, ?, ?, ?, ?, 1, 1, '[{"type":"TEXT","text":"hi"}]'::jsonb, 'ContextFlow uses dual-anchor verification.')
                """,
                priorTurnId,
                projectId,
                convId,
                stageId,
                priorReqId);

        UUID credId = UUID.randomUUID();
        EnvelopeCryptoService.EncryptedSecret sealed =
                crypto.encrypt(DEMO_USER, credId, "AIzaSy-worker-secret-key");
        jdbc.update(
                """
                INSERT INTO contextflow.ai_credentials (
                    id, owner_scope, owner_user_id, credential_version, status, masked_label,
                    encrypted_secret, wrapped_dek, kek_version, declared_tier, verified_at
                )
                VALUES (?, 'USER', ?, 1, 'ACTIVE', '****-key', ?, ?, ?, 'PAID', now())
                """,
                credId,
                DEMO_USER,
                sealed.getEncryptedSecret(),
                sealed.getWrappedDek(),
                sealed.getKekVersion());

        UUID platId = UUID.randomUUID();
        EnvelopeCryptoService.EncryptedSecret platSealed =
                crypto.encrypt(null, platId, "AIzaSy-platform-paid-key");
        jdbc.update(
                """
                INSERT INTO contextflow.ai_credentials (
                    id, owner_scope, owner_user_id, credential_version, status, masked_label,
                    encrypted_secret, wrapped_dek, kek_version, declared_tier, verified_at
                )
                VALUES (?, 'PLATFORM', NULL, 1, 'ACTIVE', '****-plat', ?, ?, ?, 'PAID', now())
                """,
                platId,
                platSealed.getEncryptedSecret(),
                platSealed.getWrappedDek(),
                platSealed.getKekVersion());
    }

    @Test
    void processesAcceptedChatAtomicallyRewritesQuoteIdsAndIngestsMainTurn() throws Exception {
        when(embeddingClient.embedBatch(any(), anyString()))
                .thenReturn(
                        EmbeddingBatchResponse.builder()
                                .vectors(List.of(unitVector1536()))
                                .build());

        AtomicReference<String> seenApiKey = new AtomicReference<>();
        AtomicReference<InternalStreamInput> seenInput = new AtomicReference<>();
        when(aiStreamClient.streamChat(any(), any(), anyString(), any()))
                .thenAnswer(inv -> {
                    UUID reqId = inv.getArgument(0);
                    InternalStreamInput input = inv.getArgument(1);
                    String key = inv.getArgument(2);
                    AiStreamListener listener = inv.getArgument(3);
                    seenApiKey.set(key);
                    seenInput.set(input);
                    listener.onDispatched(
                            new ProviderDispatchedPayload(
                                    input.getCorrelationId(),
                                    input.getProviderCallId(),
                                    Instant.now(),
                                    "prov-req-1"));
                    listener.onDelta("Phan ");
                    listener.onDelta("hoi ".repeat(60)); // forces >= 200 char coalesced flush
                    listener.onDelta("cuoi.");
                    return InternalStreamOutcome.builder()
                            .completed(true)
                            .dispatched(true)
                            .occurredAt(Instant.now())
                            .completedAt(Instant.now())
                            .providerRequestId("prov-req-1")
                            .assistantText("Phan " + "hoi ".repeat(60) + "cuoi.")
                            .nativeOutputSteps(List.of(Map.of("role", "model", "text", "final")))
                            .finishReason("STOP")
                            .usageStatus("AVAILABLE")
                            .usage(new InternalUsagePayload(120L, 45L, 175L, 10L, 5L))
                            .build();
                });

        String quoteSnippet = "dual-anchor verification";
        String fullPriorText = "User: hi\nAssistant: ContextFlow uses dual-anchor verification.";
        int start = fullPriorText.indexOf(quoteSnippet);
        int end = start + quoteSnippet.length();

        String bodyJson =
                json.writeValueAsString(
                        Map.of(
                                "projectId",
                                projectId.toString(),
                                "conversationId",
                                convId.toString(),
                                "mainStageId",
                                stageId.toString(),
                                "userContentBlocks",
                                List.of(
                                        Map.of("type", "TEXT", "text", "Explain "),
                                        Map.of("type", "QUOTE_REF", "quoteRefId", "q-local-1")),
                                "quotes",
                                List.of(
                                        Map.of(
                                                "quoteRefId",
                                                "q-local-1",
                                                "sourceKind",
                                                "MAIN_TURN",
                                                "sourceId",
                                                priorTurnId.toString(),
                                                "sourceRevision",
                                                "1",
                                                "locator",
                                                Map.of(
                                                        "charStart",
                                                        start,
                                                        "charEnd",
                                                        end,
                                                        "prefixAnchor",
                                                        "uses ",
                                                        "suffixAnchor",
                                                        "."),
                                                "contentHashSha256Hex",
                                                sha256Hex(quoteSnippet),
                                                "snapshotText",
                                                quoteSnippet)),
                                "mainReferences",
                                List.of(
                                        Map.of(
                                                "granularity",
                                                "TURN",
                                                "targetStageId",
                                                stageId.toString(),
                                                "targetTurnId",
                                                priorTurnId.toString()))));

        MvcResult acceptedRes =
                mvc.perform(
                                post("/api/v1/ai/chat-requests")
                                        .header("Idempotency-Key", "worker-happy-1")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(bodyJson))
                        .andExpect(status().isAccepted())
                        .andReturn();

        UUID requestId =
                UUID.fromString(
                        json.readTree(acceptedRes.getResponse().getContentAsString())
                                .get("requestId")
                                .asText());

        boolean processed = worker.processNextAccepted();
        assertTrue(processed);

        assertEquals("AIzaSy-worker-secret-key", seenApiKey.get());
        assertNotNull(seenInput.get());
        assertEquals("CHAT_MAIN", seenInput.get().getTaskType());
        assertEquals("gemini-3.8-flash", seenInput.get().getProviderOptions().getModel());

        var reqRow =
                jdbc.queryForMap(
                        """
                        SELECT status, error_code, finished_at, queued_input, worker_token, lease_expires_at, last_event_id
                        FROM contextflow.ai_requests WHERE id = ?
                        """,
                        requestId);
        assertEquals(
                "COMPLETED",
                reqRow.get("status"),
                () ->
                        "error_code="
                                + reqRow.get("error_code")
                                + ", events="
                                + eventRepository.findEventsAfter(requestId, 0L));
        assertNotNull(reqRow.get("finished_at"));
        assertNull(reqRow.get("queued_input"));
        assertNull(reqRow.get("worker_token"));
        assertNull(reqRow.get("lease_expires_at"));

        List<AiRequestEventRecord> events = eventRepository.findEventsAfter(requestId, 0L);
        List<String> eventTypes = events.stream().map(AiRequestEventRecord::getEventType).toList();
        assertThat(eventTypes).doesNotContain("retrieval.degraded");
        assertEquals("request.accepted", eventTypes.getFirst());
        assertEquals("assistant.started", eventTypes.get(1));
        assertTrue(eventTypes.stream().anyMatch("assistant.delta"::equals));
        assertEquals("assistant.completed", eventTypes.getLast());

        JsonNode completedPayload = json.readTree(events.getLast().getPayloadJson());
        UUID committedTurnId = UUID.fromString(completedPayload.get("turnId").asText());
        assertEquals(2L, completedPayload.get("sequenceNo").asLong());
        assertEquals("STOP", completedPayload.get("finishReason").asText());
        assertEquals("gemini-3.8-flash", completedPayload.get("modelUsed").asText());
        assertEquals("PAID", completedPayload.get("effectivePrivacyTier").asText());
        assertEquals("AVAILABLE", completedPayload.get("usageStatus").asText());
        assertEquals(120L, completedPayload.get("usage").get("totalInputTokens").asLong());
        assertEquals(45L, completedPayload.get("usage").get("totalOutputTokens").asLong());
        assertEquals(5L, completedPayload.get("usage").get("totalThoughtTokens").asLong());
        assertEquals(10L, completedPayload.get("usage").get("totalCachedTokens").asLong());
        assertEquals(175L, completedPayload.get("usage").get("totalTokens").asLong());

        // Check rewritten UUID in turns.user_content_blocks matches turn_quote_references.id
        UUID quoteRowId =
                jdbc.queryForObject(
                        "SELECT id FROM contextflow.turn_quote_references WHERE turn_id = ?",
                        UUID.class,
                        committedTurnId);
        String blocksJson =
                jdbc.queryForObject(
                        "SELECT user_content_blocks::text FROM contextflow.turns WHERE id = ?",
                        String.class,
                        committedTurnId);
        JsonNode blocksNode = json.readTree(blocksJson);
        assertEquals(quoteRowId.toString(), blocksNode.get(1).get("quoteRefId").asText());

        // Check turn_main_references & continuity_turn_entries
        assertEquals(
                1L,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.turn_main_references WHERE turn_id = ?",
                        Long.class,
                        committedTurnId));
        assertEquals(
                1L,
                jdbc.queryForObject(
                        "SELECT ordinal FROM contextflow.continuity_turn_entries WHERE epoch_id = ? AND turn_id = ?",
                        Long.class,
                        epochId,
                        committedTurnId));

        // Check KnowledgeIngestionService ingested the committed Main Turn into KB + outbox
        assertEquals(
                1L,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.knowledge_items WHERE item_type = 'MAIN_TURN' AND source_turn_id = ?",
                        Long.class,
                        committedTurnId));
        assertEquals(
                1L,
                jdbc.queryForObject(
                        """
                        SELECT count(*) FROM contextflow.embedding_outbox o
                        JOIN contextflow.knowledge_chunks c ON c.id = o.chunk_id
                        JOIN contextflow.knowledge_items k ON k.id = c.knowledge_item_id
                        WHERE k.source_turn_id = ?
                        """,
                        Long.class,
                        committedTurnId));
    }

    @Test
    void commitsBranchChatUnderLockedMainAndEnforcesOpaqueNativeBudgetBeforeNextAcceptance()
            throws Exception {
        String base =
                "/api/v1/projects/" + projectId + "/conversations/" + convId + "/stages/" + stageId;
        var created =
                mvc.perform(
                                post(base + "/sub-branches")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                json.writeValueAsBytes(
                                                        Map.of(
                                                                "anchorTurnId",
                                                                priorTurnId,
                                                                "title",
                                                                "Side"))))
                        .andExpect(status().isCreated())
                        .andReturn();
        UUID branch =
                UUID.fromString(
                        json.readTree(created.getResponse().getContentAsByteArray())
                                .get("id")
                                .asText());
        mvc.perform(post(base + "/rollover")).andExpect(status().isCreated());
        when(embeddingClient.embedBatch(any(), anyString()))
                .thenReturn(
                        EmbeddingBatchResponse.builder()
                                .vectors(List.of(unitVector1536()))
                                .build());
        when(aiStreamClient.streamChat(any(), any(), anyString(), any()))
                .thenAnswer(inv -> {
                    InternalStreamInput input = inv.getArgument(1);
                    assertThat(input.getTaskType()).isEqualTo("CHAT_SUB_BRANCH");
                    assertThat(input.getPrompt().getContinuity()).isEmpty();
                    assertThat(input.getPrompt().getKnowledgeAndEvidence().getHistory())
                            .extracting("content")
                            .anyMatch(
                                    value -> value.toString().contains("dual-anchor verification"));
                    return InternalStreamOutcome.builder()
                            .completed(true)
                            .dispatched(true)
                            .occurredAt(Instant.now())
                            .completedAt(Instant.now())
                            .assistantText("Branch reply")
                            .nativeOutputSteps(
                                    List.of(
                                            Map.of(
                                                    "type",
                                                    "thought",
                                                    "signature",
                                                    "s".repeat(3500))))
                            .finishReason("STOP")
                            .usageStatus("UNAVAILABLE")
                            .build();
                });
        String body =
                json.writeValueAsString(
                        Map.of(
                                "projectId",
                                projectId,
                                "conversationId",
                                convId,
                                "mainStageId",
                                stageId,
                                "subBranchId",
                                branch,
                                "userContentBlocks",
                                List.of(Map.of("type", "TEXT", "text", "Explain"))));
        mvc.perform(
                        post("/api/v1/ai/chat-requests")
                                .header("Idempotency-Key", "branch-1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isAccepted());
        assertTrue(worker.processNextAccepted());
        UUID turn =
                jdbc.queryForObject(
                        "SELECT id FROM contextflow.turns WHERE sub_branch_id=?",
                        UUID.class,
                        branch);
        assertEquals(
                0L,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.knowledge_items WHERE source_turn_id=?",
                        Long.class,
                        turn));
        jdbc.update(
                "INSERT INTO contextflow.platform_settings(setting_key,setting_value) VALUES ('max_input_tokens_soft_cap','200'::jsonb) ON CONFLICT(setting_key) DO UPDATE SET setting_value=excluded.setting_value");
        try {
            mvc.perform(
                            post("/api/v1/ai/chat-requests")
                                    .header("Idempotency-Key", "branch-2")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(body))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(
                            org.springframework.test.web.servlet.result.MockMvcResultMatchers
                                    .jsonPath("$.error.code")
                                    .value("BRANCH_CONTEXT_LIMIT"));
            assertEquals(
                    0L,
                    jdbc.queryForObject(
                            "SELECT count(*) FROM contextflow.operation_receipts WHERE project_id=? AND idempotency_key='branch-2'",
                            Long.class,
                            projectId));
        } finally {
            jdbc.update(
                    "DELETE FROM contextflow.platform_settings WHERE setting_key='max_input_tokens_soft_cap'");
        }
    }

    @Test
    void emitsRetrievalDegradedBeforeAssistantStartedWhenVectorSearchFails() throws Exception {
        when(embeddingClient.embedBatch(any(), anyString()))
                .thenThrow(
                        new EmbeddingClientException(
                                ProviderErrorCategory.TRANSIENT_RETRYABLE,
                                "EMBED_DOWN",
                                true,
                                null,
                                false,
                                "down"));
        when(aiStreamClient.streamChat(any(), any(), anyString(), any()))
                .thenAnswer(inv -> {
                    AiStreamListener l = inv.getArgument(3);
                    l.onDelta("Fallback answer");
                    return InternalStreamOutcome.builder()
                            .completed(true)
                            .assistantText("Fallback answer")
                            .finishReason("STOP")
                            .usageStatus("UNAVAILABLE")
                            .build();
                });

        String payload =
                json.writeValueAsString(
                        Map.of(
                                "projectId",
                                projectId.toString(),
                                "conversationId",
                                convId.toString(),
                                "mainStageId",
                                stageId.toString(),
                                "userContentBlocks",
                                List.of(Map.of("type", "TEXT", "text", "Find notes"))));

        MvcResult acceptedRes =
                mvc.perform(
                                post("/api/v1/ai/chat-requests")
                                        .header("Idempotency-Key", "worker-degraded-1")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(payload))
                        .andExpect(status().isAccepted())
                        .andReturn();
        UUID requestId =
                UUID.fromString(
                        json.readTree(acceptedRes.getResponse().getContentAsString())
                                .get("requestId")
                                .asText());

        assertTrue(worker.processNextAccepted());

        List<AiRequestEventRecord> events = eventRepository.findEventsAfter(requestId, 0L);
        List<String> eventTypes = events.stream().map(AiRequestEventRecord::getEventType).toList();
        int degradedIdx = eventTypes.indexOf("retrieval.degraded");
        int startedIdx = eventTypes.indexOf("assistant.started");
        assertTrue(degradedIdx > 0);
        assertTrue(degradedIdx < startedIdx);

        JsonNode degradedPayload = json.readTree(events.get(degradedIdx).getPayloadJson());
        assertEquals("PARTIAL", degradedPayload.get("overallStatus").asText());
        assertEquals(
                "VECTOR_SEARCH",
                degradedPayload.get("components").get(0).get("component").asText());
        assertEquals(
                "COMPLETED",
                jdbc.queryForObject(
                        "SELECT status FROM contextflow.ai_requests WHERE id = ?",
                        String.class,
                        requestId));
        assertEquals(
                1L,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.turns WHERE request_id = ?",
                        Long.class,
                        requestId));
    }

    @Test
    void expiredWorkerLeaseReclaimsRequestToFailedAndBroadcastsEvent() {
        UUID expiredReqId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.ai_requests (
                    id, user_id, project_id, conversation_id, main_stage_id, epoch_id,
                    idempotency_key, payload_hash, correlation_id, status,
                    queued_input, worker_token, lease_expires_at, last_event_id
                )
                VALUES (?, ?, ?, ?, ?, ?, 'expired-lease', decode(repeat('cd', 32), 'hex'), ?, 'IN_PROGRESS',
                        '{}'::jsonb, ?, now() - interval '15 seconds', 1)
                """,
                expiredReqId,
                DEMO_USER,
                projectId,
                convId,
                stageId,
                epochId,
                UUID.randomUUID(),
                UUID.randomUUID());

        List<AiRequestEventRecord> received = new ArrayList<>();
        Runnable unsub = broadcaster.subscribe(expiredReqId, received::add);
        try {
            int reclaimed = worker.reclaimExpiredLeases();
            assertEquals(1, reclaimed);

            var row =
                    jdbc.queryForMap(
                            """
                            SELECT status, error_code, worker_token, lease_expires_at, queued_input, finished_at
                            FROM contextflow.ai_requests WHERE id = ?
                            """,
                            expiredReqId);
            assertEquals("FAILED", row.get("status"));
            assertEquals("WORKER_LEASE_EXPIRED", row.get("error_code"));
            assertNull(row.get("worker_token"));
            assertNull(row.get("lease_expires_at"));
            assertNull(row.get("queued_input"));
            assertNotNull(row.get("finished_at"));

            List<AiRequestEventRecord> events = eventRepository.findEventsAfter(expiredReqId, 1L);
            assertThat(events).hasSize(1);
            assertEquals("request.failed", events.getFirst().getEventType());
            assertFalse(received.isEmpty());
        } finally {
            unsub.run();
        }
    }

    private static List<Double> unitVector1536() {
        List<Double> v = new ArrayList<>(1536);
        for (int i = 0; i < 1536; i++) {
            v.add(i == 0 ? 1.0 : 0.0);
        }
        return v;
    }

    private static String sha256Hex(String value) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : digest) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
