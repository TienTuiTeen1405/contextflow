package com.contextflow.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.ai.client.AiStreamClient;
import com.contextflow.ai.client.AiStreamClient.AiStreamListener;
import com.contextflow.ai.client.InternalStreamOutcome;
import com.contextflow.ai.repository.AiRequestEventRecord;
import com.contextflow.ai.repository.AiRequestEventRepository;
import com.contextflow.ai.service.ChatBackgroundWorker;
import com.contextflow.ai.service.ChatErrorMapper;
import com.contextflow.ai.service.ChatErrorMapper.MappedChatError;
import com.contextflow.ai.service.ContinuityEpochBootstrap;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.credential.crypto.EnvelopeCryptoService;
import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.knowledge.dto.ProviderErrorCategory;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
class ChatWorkerFailureAndGuardIntegrationTest {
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
    private final ChatBackgroundWorker worker;
    private final AiRequestEventRepository eventRepository;

    @MockitoBean private AiStreamClient aiStreamClient;

    private UUID projectId;
    private UUID convId;
    private UUID stageId;
    private UUID epochId;
    private UUID credId;

    @BeforeEach
    void setup() throws Exception {
        jdbc.update("DELETE FROM contextflow.operation_receipts");
        jdbc.update("DELETE FROM contextflow.ai_credentials");
        jdbc.update("DELETE FROM contextflow.projects");

        projectId = UUID.randomUUID();
        convId = UUID.randomUUID();
        stageId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.projects (id, owner_user_id, name) VALUES (?, ?, 'GuardProj')",
                projectId,
                DEMO_USER);
        jdbc.update(
                "INSERT INTO contextflow.conversations (id, project_id, title) VALUES (?, ?, 'Conv')",
                convId,
                projectId);
        jdbc.update(
                "INSERT INTO contextflow.main_stages (id, project_id, conversation_id, stage_order, title) VALUES (?, ?, ?, 1, 'Main 1')",
                stageId,
                projectId,
                convId);
        epochId = epochBootstrap.initializeForMainStage(projectId, convId, stageId);
        credId = insertUserCred(1L, "ACTIVE");
    }

    @Test
    void mapsAllSevenProviderCategoriesAndDispatchUncertainSafelyWithoutLeaks() throws Exception {
        MappedChatError rateLimited =
                ChatErrorMapper.mapStreamFailure(
                        InternalStreamOutcome.builder()
                                .errorCategory(ProviderErrorCategory.RATE_LIMIT_RETRYABLE)
                                .errorCode("429_RAW_UPSTREAM_LEAK")
                                .retryable(true)
                                .retryAfterSeconds(17)
                                .build());
        assertEquals(ErrorCode.PROVIDER_RATE_LIMITED, rateLimited.getErrorCode());
        assertTrue(rateLimited.isRetryable());
        assertEquals(17, rateLimited.getRetryAfterSeconds());
        assertFalse(rateLimited.getUserMessage().contains("RAW_UPSTREAM_LEAK"));

        MappedChatError quota =
                ChatErrorMapper.mapStreamFailure(
                        InternalStreamOutcome.builder()
                                .errorCategory(ProviderErrorCategory.HARD_QUOTA_BLOCKED)
                                .errorCode("QUOTA_DAILY")
                                .build());
        assertEquals(ErrorCode.PROVIDER_QUOTA_EXHAUSTED, quota.getErrorCode());
        assertFalse(quota.isRetryable());

        MappedChatError userCred =
                ChatErrorMapper.mapStreamFailure(
                        InternalStreamOutcome.builder()
                                .errorCategory(ProviderErrorCategory.CONFIGURATION_BLOCKED)
                                .errorCode("INVALID_API_KEY")
                                .build());
        assertEquals(ErrorCode.USER_CREDENTIAL_UNAVAILABLE, userCred.getErrorCode());

        MappedChatError platformCred =
                ChatErrorMapper.mapStreamFailure(
                        InternalStreamOutcome.builder()
                                .errorCategory(ProviderErrorCategory.CONFIGURATION_BLOCKED)
                                .errorCode("PLATFORM_CREDENTIAL_UNAVAILABLE")
                                .build());
        assertEquals(ErrorCode.PLATFORM_CREDENTIAL_UNAVAILABLE, platformCred.getErrorCode());

        MappedChatError permInput =
                ChatErrorMapper.mapStreamFailure(
                        InternalStreamOutcome.builder()
                                .errorCategory(ProviderErrorCategory.PERMANENT_INPUT_ERROR)
                                .build());
        assertEquals(ErrorCode.VALIDATION_ERROR, permInput.getErrorCode());

        MappedChatError stageLimit =
                ChatErrorMapper.mapStreamFailure(
                        InternalStreamOutcome.builder()
                                .errorCategory(ProviderErrorCategory.PERMANENT_INPUT_ERROR)
                                .errorCode("STAGE_CONTEXT_LIMIT")
                                .build());
        assertEquals(ErrorCode.STAGE_CONTEXT_LIMIT, stageLimit.getErrorCode());

        MappedChatError sourceDeleted =
                ChatErrorMapper.mapStreamFailure(
                        InternalStreamOutcome.builder()
                                .errorCategory(ProviderErrorCategory.SOURCE_INVALIDATED)
                                .build());
        assertEquals(ErrorCode.SOURCE_DELETED, sourceDeleted.getErrorCode());

        MappedChatError transientErr =
                ChatErrorMapper.mapStreamFailure(
                        InternalStreamOutcome.builder()
                                .errorCategory(ProviderErrorCategory.TRANSIENT_RETRYABLE)
                                .retryable(true)
                                .build());
        assertEquals(ErrorCode.PROVIDER_UNAVAILABLE, transientErr.getErrorCode());
        assertTrue(transientErr.isRetryable());

        MappedChatError reviewErr =
                ChatErrorMapper.mapStreamFailure(
                        InternalStreamOutcome.builder()
                                .errorCategory(ProviderErrorCategory.UNKNOWN_REQUIRES_REVIEW)
                                .retryable(true)
                                .build());
        assertEquals(ErrorCode.PROVIDER_UNAVAILABLE, reviewErr.getErrorCode());
        assertFalse(reviewErr.isRetryable());

        MappedChatError uncertain =
                ChatErrorMapper.mapStreamFailure(
                        InternalStreamOutcome.builder()
                                .dispatchUncertain(true)
                                .errorCategory(ProviderErrorCategory.TRANSIENT_RETRYABLE)
                                .retryable(true)
                                .build());
        assertEquals(ErrorCode.PROVIDER_UNAVAILABLE, uncertain.getErrorCode());
        assertFalse(uncertain.isRetryable());
        assertNull(uncertain.getRetryAfterSeconds());

        // End-to-end DB + event persistence for RATE_LIMIT_RETRYABLE failure
        when(aiStreamClient.streamChat(any(), any(), anyString(), any()))
                .thenReturn(
                        InternalStreamOutcome.builder()
                                .completed(false)
                                .dispatched(true)
                                .errorCategory(ProviderErrorCategory.RATE_LIMIT_RETRYABLE)
                                .errorCode("GEMINI_RAW_KEY_AIzaSy-secret")
                                .retryable(true)
                                .retryAfterSeconds(19)
                                .build());

        UUID requestId = submitChat("guard-rate-limit");
        assertTrue(worker.processNextAccepted());

        var reqRow =
                jdbc.queryForMap(
                        "SELECT status, error_code, queued_input, worker_token FROM contextflow.ai_requests WHERE id = ?",
                        requestId);
        assertEquals("FAILED", reqRow.get("status"));
        assertEquals("PROVIDER_RATE_LIMITED", reqRow.get("error_code"));
        assertNull(reqRow.get("queued_input"));
        assertNull(reqRow.get("worker_token"));
        assertEquals(
                0L,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.turns WHERE project_id = ?",
                        Long.class,
                        projectId));

        List<AiRequestEventRecord> events = eventRepository.findEventsAfter(requestId, 0L);
        AiRequestEventRecord failedEvent = events.getLast();
        assertEquals("request.failed", failedEvent.getEventType());
        assertFalse(failedEvent.getPayloadJson().contains("AIzaSy"));
        assertFalse(failedEvent.getPayloadJson().contains("GEMINI_RAW_KEY"));
        JsonNode payload = json.readTree(failedEvent.getPayloadJson());
        assertEquals("PROVIDER_RATE_LIMITED", payload.get("errorCode").asText());
        assertTrue(payload.get("retryable").asBoolean());
        assertEquals(19, payload.get("retryAfterSeconds").asInt());
    }

    @Test
    void midStreamCancelNeverCommitsTurnOrOverwritesCancelledTerminalEvent() throws Exception {
        when(aiStreamClient.streamChat(any(), any(), anyString(), any()))
                .thenAnswer(inv -> {
                    UUID reqId = inv.getArgument(0);
                    AiStreamListener l = inv.getArgument(3);
                    l.onDelta("Partial before cancel");
                    mvc.perform(post("/api/v1/ai/requests/" + reqId + "/cancel"))
                            .andExpect(status().isOk());
                    return InternalStreamOutcome.builder()
                            .completed(true)
                            .assistantText("Should not commit")
                            .finishReason("STOP")
                            .build();
                });

        UUID reqId = submitChat("guard-cancel-mid");
        assertTrue(worker.processNextAccepted());

        assertEquals(
                "CANCELLED",
                jdbc.queryForObject(
                        "SELECT status FROM contextflow.ai_requests WHERE id = ?",
                        String.class,
                        reqId));
        assertZeroTurnsAndZeroContinuity();
        List<String> types =
                eventRepository.findEventsAfter(reqId, 0L).stream()
                        .map(AiRequestEventRecord::getEventType)
                        .toList();
        assertThat(types).contains("request.cancelled");
        assertThat(types).doesNotContain("assistant.completed", "request.failed");
    }

    @Test
    void midStreamRevokedCredentialBlocksCommit() throws Exception {
        when(aiStreamClient.streamChat(any(), any(), anyString(), any()))
                .thenAnswer(inv -> {
                    jdbc.update(
                            "UPDATE contextflow.ai_credentials SET status = 'REVOKED' WHERE id = ?",
                            credId);
                    return InternalStreamOutcome.builder()
                            .completed(true)
                            .assistantText("Late text")
                            .finishReason("STOP")
                            .build();
                });
        UUID reqCred = submitChat("guard-revoked");
        assertTrue(worker.processNextAccepted());
        assertEquals(
                "USER_CREDENTIAL_UNAVAILABLE",
                jdbc.queryForObject(
                        "SELECT error_code FROM contextflow.ai_requests WHERE id = ?",
                        String.class,
                        reqCred));
        assertZeroTurnsAndZeroContinuity();
    }

    @Test
    void midStreamInvalidatedEpochBlocksCommit() throws Exception {
        when(aiStreamClient.streamChat(any(), any(), anyString(), any()))
                .thenAnswer(inv -> {
                    jdbc.update(
                            "UPDATE contextflow.continuity_epochs SET status = 'INVALIDATED', invalidation_reason = 'MANUAL_RESET' WHERE id = ?",
                            epochId);
                    return InternalStreamOutcome.builder()
                            .completed(true)
                            .assistantText("Late text")
                            .finishReason("STOP")
                            .build();
                });
        UUID reqEpoch = submitChat("guard-epoch");
        assertTrue(worker.processNextAccepted());
        assertEquals(
                "PROVIDER_UNAVAILABLE",
                jdbc.queryForObject(
                        "SELECT error_code FROM contextflow.ai_requests WHERE id = ?",
                        String.class,
                        reqEpoch));
        assertZeroTurnsAndZeroContinuity();
    }

    @Test
    void midStreamDeletingProjectBlocksCommit() throws Exception {
        when(aiStreamClient.streamChat(any(), any(), anyString(), any()))
                .thenAnswer(inv -> {
                    jdbc.update(
                            "UPDATE contextflow.projects SET status = 'DELETING' WHERE id = ?",
                            projectId);
                    return InternalStreamOutcome.builder()
                            .completed(true)
                            .assistantText("Late text")
                            .finishReason("STOP")
                            .build();
                });
        UUID reqDel = submitChat("guard-deleting");
        assertTrue(worker.processNextAccepted());
        assertEquals(
                "PROJECT_DELETING",
                jdbc.queryForObject(
                        "SELECT error_code FROM contextflow.ai_requests WHERE id = ?",
                        String.class,
                        reqDel));
        assertZeroTurnsAndZeroContinuity();
    }

    @Test
    void rotatedUserCredentialWithNewActiveSiblingCommitsPerCfDec045() throws Exception {
        when(aiStreamClient.streamChat(any(), any(), anyString(), any()))
                .thenAnswer(inv -> {
                    // Rotate cred v1 and insert new ACTIVE cred v2 mid-stream (CF-DEC-045)
                    jdbc.update(
                            "UPDATE contextflow.ai_credentials SET status = 'ROTATED' WHERE id = ?",
                            credId);
                    insertUserCred(2L, "ACTIVE");
                    return InternalStreamOutcome.builder()
                            .completed(true)
                            .assistantText("Committed after rotation")
                            .finishReason("STOP")
                            .usageStatus("AVAILABLE")
                            .build();
                });

        UUID reqId = submitChat("guard-rotate-ok");
        assertTrue(worker.processNextAccepted());

        assertEquals(
                "COMPLETED",
                jdbc.queryForObject(
                        "SELECT status FROM contextflow.ai_requests WHERE id = ?",
                        String.class,
                        reqId));
        assertEquals(
                1L,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.turns WHERE request_id = ?",
                        Long.class,
                        reqId));
        assertEquals(
                1L,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.continuity_turn_entries WHERE project_id = ?",
                        Long.class,
                        projectId));
    }

    private UUID submitChat(String key) throws Exception {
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
        MvcResult res =
                mvc.perform(
                                post("/api/v1/ai/chat-requests")
                                        .header("Idempotency-Key", key)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(payload))
                        .andExpect(status().isAccepted())
                        .andReturn();
        return UUID.fromString(
                json.readTree(res.getResponse().getContentAsString()).get("requestId").asText());
    }

    private UUID insertUserCred(long version, String status) throws Exception {
        UUID id = UUID.randomUUID();
        EnvelopeCryptoService.EncryptedSecret sealed =
                crypto.encrypt(DEMO_USER, id, "AIzaSy-guard-key-" + version);
        jdbc.update(
                """
                INSERT INTO contextflow.ai_credentials (
                    id, owner_scope, owner_user_id, credential_version, status, masked_label,
                    encrypted_secret, wrapped_dek, kek_version, declared_tier, verified_at
                )
                VALUES (?, 'USER', ?, ?, ?, '****-grd', ?, ?, ?, 'PAID', now())
                """,
                id,
                DEMO_USER,
                version,
                status,
                sealed.getEncryptedSecret(),
                sealed.getWrappedDek(),
                sealed.getKekVersion());
        return id;
    }

    private void assertZeroTurnsAndZeroContinuity() {
        assertEquals(
                0L,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.turns WHERE project_id = ?",
                        Long.class,
                        projectId));
        assertEquals(
                0L,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.continuity_turn_entries WHERE project_id = ?",
                        Long.class,
                        projectId));
    }
}
