package com.contextflow.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
import com.contextflow.ai.service.ChatBackgroundWorker;
import com.contextflow.ai.service.ContinuityEpochBootstrap;
import com.contextflow.credential.crypto.EnvelopeCryptoService;
import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.knowledge.client.EmbeddingClientException;
import com.contextflow.knowledge.dto.EmbeddingBatchResponse;
import com.contextflow.knowledge.dto.EmbeddingUsageDto;
import com.contextflow.knowledge.dto.ProviderErrorCategory;
import com.contextflow.knowledge.port.EmbeddingClient;
import com.contextflow.knowledge.worker.EmbeddingOutboxWorker;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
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
class UsageAndAuditTrackingIntegrationTest {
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
                "CF_CREDENTIAL_KEK_V1", () -> Base64.getEncoder().encodeToString(new byte[32]));
    }

    private final MockMvc mvc;
    private final ObjectMapper json;
    private final JdbcTemplate jdbc;
    private final ContinuityEpochBootstrap epochBootstrap;
    private final EnvelopeCryptoService crypto;
    private final ChatBackgroundWorker chatWorker;
    private final EmbeddingOutboxWorker outboxWorker;

    @MockitoBean private AiStreamClient aiStreamClient;
    @MockitoBean private EmbeddingClient embeddingClient;

    private UUID projectId;
    private UUID convId;
    private UUID stageId;
    private UUID indexGenId;

    @BeforeEach
    void setup() throws Exception {
        jdbc.update("DELETE FROM contextflow.ai_usage_records");
        jdbc.update("DELETE FROM contextflow.ai_execution_audits");
        jdbc.update("DELETE FROM contextflow.user_usage_counters");
        jdbc.update("DELETE FROM contextflow.operation_receipts");
        jdbc.update("DELETE FROM contextflow.ai_credentials");
        jdbc.update("DELETE FROM contextflow.projects");

        projectId = UUID.randomUUID();
        convId = UUID.randomUUID();
        stageId = UUID.randomUUID();
        indexGenId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.projects (id, owner_user_id, name) VALUES (?, ?, 'UsageProj')",
                projectId,
                DEMO_USER);
        jdbc.update(
                "INSERT INTO contextflow.conversations (id, project_id, title) VALUES (?, ?, 'UsageConv')",
                convId,
                projectId);
        jdbc.update(
                "INSERT INTO contextflow.main_stages (id, project_id, conversation_id, stage_order, title) VALUES (?, ?, ?, 1, 'Main 1')",
                stageId,
                projectId,
                convId);
        epochBootstrap.initializeForMainStage(projectId, convId, stageId);
        jdbc.update(
                """
                INSERT INTO contextflow.index_generations (
                    id, project_id, embedding_model, output_dimensionality, status, activated_at
                )
                VALUES (?, ?, 'gemini-embedding-001', 1536, 'ACTIVE', now())
                """,
                indexGenId,
                projectId);

        insertCred(DEMO_USER, "USER", "AIzaSy-usage-user-secret");
        insertCred(null, "PLATFORM", "AIzaSy-usage-plat-secret");
    }

    @Test
    void tracksChatQueryAndOutboxEmbeddingsIdempotentlyAndPreservesAfterConversationDelete()
            throws Exception {
        String periodKey =
                DateTimeFormatter.ofPattern("yyyy-MM")
                        .withZone(ZoneOffset.UTC)
                        .format(Instant.now());

        when(embeddingClient.embedBatch(any(), anyString()))
                .thenReturn(
                        EmbeddingBatchResponse.builder()
                                .dispatched(true)
                                .occurredAt(Instant.now())
                                .completedAt(Instant.now())
                                .providerRequestId("emb-1")
                                .vectors(List.of(unitVector1536()))
                                .usageStatus("AVAILABLE")
                                .usage(new EmbeddingUsageDto(25L, 0L, 25L, 0L, 0L))
                                .build());

        when(aiStreamClient.streamChat(any(), any(), anyString(), any()))
                .thenAnswer(inv -> {
                    InternalStreamInput input = inv.getArgument(1);
                    AiStreamListener listener = inv.getArgument(3);
                    listener.onDispatched(
                            new ProviderDispatchedPayload(
                                    input.getCorrelationId(),
                                    input.getProviderCallId(),
                                    Instant.now(),
                                    "chat-prov-1"));

                    // Mid-stream IN_PROGRESS usage row & request_counted must already be saved
                    var midRow =
                            jdbc.queryForMap(
                                    """
                                    SELECT execution_status, request_counted, owner_scope
                                    FROM contextflow.ai_usage_records WHERE provider_call_id = ?
                                    """,
                                    input.getProviderCallId());
                    assertEquals("IN_PROGRESS", midRow.get("execution_status"));
                    assertEquals(true, midRow.get("request_counted"));
                    assertEquals("USER", midRow.get("owner_scope"));

                    listener.onDelta("Usage tracked answer.");
                    return InternalStreamOutcome.builder()
                            .completed(true)
                            .dispatched(true)
                            .occurredAt(Instant.now())
                            .completedAt(Instant.now())
                            .providerRequestId("chat-prov-1")
                            .assistantText("Usage tracked answer.")
                            .finishReason("STOP")
                            .usageStatus("AVAILABLE")
                            .usage(new InternalUsagePayload(150L, 60L, 210L, 0L, 0L))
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
                                List.of(
                                        Map.of(
                                                "type",
                                                "TEXT",
                                                "text",
                                                "Unique secret prompt XYZ"))));
        MvcResult accepted =
                mvc.perform(
                                post("/api/v1/ai/chat-requests")
                                        .header("Idempotency-Key", "usage-happy-1")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(payload))
                        .andExpect(status().isAccepted())
                        .andReturn();
        UUID correlationId =
                UUID.fromString(
                        json.readTree(accepted.getResponse().getContentAsString())
                                .get("correlationId")
                                .asText());

        assertTrue(chatWorker.processNextAccepted());

        // Query embedding + Chat share the SAME correlation_id
        List<Map<String, Object>> corrUsage =
                jdbc.queryForList(
                        """
                        SELECT task_type, owner_scope, execution_status, usage_status,
                               accounted_input_tokens, accounted_output_tokens
                        FROM contextflow.ai_usage_records
                        WHERE correlation_id = ?
                        ORDER BY occurred_at ASC
                        """,
                        correlationId);
        assertThat(corrUsage).hasSize(2);
        assertEquals("QUERY_EMBEDDING", corrUsage.get(0).get("task_type"));
        assertEquals("PLATFORM", corrUsage.get(0).get("owner_scope"));
        assertEquals(25L, corrUsage.get(0).get("accounted_input_tokens"));
        assertEquals("CHAT_MAIN", corrUsage.get(1).get("task_type"));
        assertEquals("USER", corrUsage.get(1).get("owner_scope"));
        assertEquals("COMPLETED", corrUsage.get(1).get("execution_status"));
        assertEquals(150L, corrUsage.get(1).get("accounted_input_tokens"));
        assertEquals(60L, corrUsage.get(1).get("accounted_output_tokens"));

        // Run outbox worker for the newly ingested Main Turn chunk -> KB_CHUNK_EMBEDDING usage
        // record
        var outboxOutcome = outboxWorker.processNextBatch();
        assertEquals(1, outboxOutcome.getCompletedCount());

        var kbRow =
                jdbc.queryForMap(
                        """
                        SELECT owner_scope, contextflow_user_id, contextflow_project_id,
                               chunk_batch_id, index_generation_id, execution_status
                        FROM contextflow.ai_usage_records
                        WHERE task_type = 'KB_CHUNK_EMBEDDING'
                        """);
        assertEquals("PLATFORM", kbRow.get("owner_scope"));
        assertEquals(DEMO_USER, kbRow.get("contextflow_user_id"));
        assertEquals(projectId, kbRow.get("contextflow_project_id"));
        assertNotNull(kbRow.get("chunk_batch_id"));
        assertEquals(indexGenId, kbRow.get("index_generation_id"));
        assertEquals("COMPLETED", kbRow.get("execution_status"));

        // user_usage_counters: 25 (query) + 150 (chat) + 25 (kb chunk) = 200 input, 60 output, 3
        // requests
        var counter =
                jdbc.queryForMap(
                        "SELECT total_input_tokens, total_output_tokens, total_requests FROM contextflow.user_usage_counters WHERE user_id = ? AND period_key = ?",
                        DEMO_USER,
                        periodKey);
        assertEquals(200L, counter.get("total_input_tokens"));
        assertEquals(60L, counter.get("total_output_tokens"));
        assertEquals(3L, counter.get("total_requests"));

        // ai_execution_audits written without secret or raw prompt text
        var audit =
                jdbc.queryForMap(
                        """
                        SELECT effective_privacy_tier, retrieval_status, evidence_sufficiency,
                               estimated_input_tokens, execution_status, source_turn_id,
                               selected_source_ids::text AS selected_json
                        FROM contextflow.ai_execution_audits WHERE correlation_id = ?
                        """,
                        correlationId);
        assertEquals("PAID", audit.get("effective_privacy_tier"));
        assertEquals("COMPLETED", audit.get("execution_status"));
        assertNotNull(audit.get("source_turn_id"));
        assertFalse(audit.get("selected_json").toString().contains("Unique secret prompt XYZ"));
        assertFalse(audit.get("selected_json").toString().contains("AIzaSy"));

        // Deleting conversation MUST preserve ai_usage_records and user_usage_counters
        jdbc.update("DELETE FROM contextflow.conversations WHERE id = ?", convId);
        assertEquals(
                3L,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.ai_usage_records WHERE contextflow_user_id = ?",
                        Long.class,
                        DEMO_USER));
        assertEquals(
                3L,
                jdbc.queryForObject(
                        "SELECT total_requests FROM contextflow.user_usage_counters WHERE user_id = ? AND period_key = ?",
                        Long.class,
                        DEMO_USER,
                        periodKey));
    }

    @Test
    void skipsUsageOnUndispatchedFailureAndRecordsUnavailableForDispatchUncertain()
            throws Exception {
        when(embeddingClient.embedBatch(any(), anyString()))
                .thenThrow(
                        new EmbeddingClientException(
                                ProviderErrorCategory.TRANSIENT_RETRYABLE,
                                "DOWN",
                                true,
                                null,
                                false,
                                "not dispatched"));

        // Case 1: Chat fails BEFORE dispatch (dispatched = false)
        when(aiStreamClient.streamChat(any(), any(), anyString(), any()))
                .thenReturn(
                        InternalStreamOutcome.builder()
                                .completed(false)
                                .dispatched(false)
                                .errorCategory(ProviderErrorCategory.RATE_LIMIT_RETRYABLE)
                                .retryable(true)
                                .retryAfterSeconds(10)
                                .build());

        submitChat("usage-nodispatch");
        assertTrue(chatWorker.processNextAccepted());
        assertEquals(
                0L,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.ai_usage_records", Long.class));
        assertEquals(
                "NOT_DISPATCHED",
                jdbc.queryForObject(
                        "SELECT effective_privacy_tier FROM contextflow.ai_execution_audits",
                        String.class));

        // Case 2: dispatchUncertain = true -> FAILED / UNAVAILABLE usage record IS persisted
        when(aiStreamClient.streamChat(any(), any(), anyString(), any()))
                .thenReturn(
                        InternalStreamOutcome.builder()
                                .completed(false)
                                .dispatched(false)
                                .dispatchUncertain(true)
                                .occurredAt(Instant.now())
                                .completedAt(Instant.now())
                                .errorCategory(ProviderErrorCategory.TRANSIENT_RETRYABLE)
                                .build());

        submitChat("usage-uncertain");
        assertTrue(chatWorker.processNextAccepted());
        var row =
                jdbc.queryForMap(
                        "SELECT execution_status, usage_status, request_counted FROM contextflow.ai_usage_records WHERE task_type = 'CHAT_MAIN'");
        assertEquals("FAILED", row.get("execution_status"));
        assertEquals("UNAVAILABLE", row.get("usage_status"));
        assertEquals(true, row.get("request_counted"));
    }

    private void submitChat(String key) throws Exception {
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
                                List.of(Map.of("type", "TEXT", "text", "Hello"))));
        mvc.perform(
                        post("/api/v1/ai/chat-requests")
                                .header("Idempotency-Key", key)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payload))
                .andExpect(status().isAccepted());
    }

    private void insertCred(UUID ownerUserId, String scope, String rawSecret) throws Exception {
        UUID id = UUID.randomUUID();
        EnvelopeCryptoService.EncryptedSecret sealed = crypto.encrypt(ownerUserId, id, rawSecret);
        jdbc.update(
                """
                INSERT INTO contextflow.ai_credentials (
                    id, owner_scope, owner_user_id, credential_version, status, masked_label,
                    encrypted_secret, wrapped_dek, kek_version, declared_tier, verified_at
                )
                VALUES (?, ?, ?, 1, 'ACTIVE', '****-usg', ?, ?, ?, 'PAID', now())
                """,
                id,
                scope,
                ownerUserId,
                sealed.getEncryptedSecret(),
                sealed.getWrappedDek(),
                sealed.getKekVersion());
    }

    private static List<Double> unitVector1536() {
        List<Double> v = new ArrayList<>(1536);
        for (int i = 0; i < 1536; i++) {
            v.add(i == 0 ? 1.0 : 0.0);
        }
        return v;
    }
}
