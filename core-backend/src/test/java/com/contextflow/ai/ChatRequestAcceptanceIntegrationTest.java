package com.contextflow.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.ai.service.ContinuityEpochBootstrap;
import com.contextflow.identity.demo.LocalDemoIdentity;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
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
class ChatRequestAcceptanceIntegrationTest {
    private static final String CHAT_URL = "/api/v1/ai/chat-requests";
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

    private UUID projectId;
    private UUID convId;
    private UUID stageId;

    @BeforeEach
    void setup() {
        jdbc.update("DELETE FROM contextflow.operation_receipts");
        jdbc.update("DELETE FROM contextflow.ai_credentials");
        jdbc.update("DELETE FROM contextflow.projects");

        projectId = UUID.randomUUID();
        convId = UUID.randomUUID();
        stageId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.projects (id, owner_user_id, name) VALUES (?, ?, 'ChatAccept')",
                projectId,
                DEMO_USER);
        jdbc.update(
                "INSERT INTO contextflow.conversations (id, project_id, title) VALUES (?, ?, 'Conv 1')",
                convId,
                projectId);
        jdbc.update(
                "INSERT INTO contextflow.main_stages (id, project_id, conversation_id, stage_order, title) VALUES (?, ?, ?, 1, 'Main 1')",
                stageId,
                projectId,
                convId);
        epochBootstrap.initializeForMainStage(projectId, convId, stageId);
    }

    @Test
    void failedPrecheckDoesNotConsumeIdempotencyKeyAndAcceptsOnceFixed() throws Exception {
        String payload = chatPayload(projectId, convId, stageId, "Explain V6");

        // Missing Idempotency-Key -> 400 VALIDATION_ERROR
        mvc.perform(post(CHAT_URL).contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        // Precheck 422 (no User Credential) -> must NOT store operation_receipts
        String idemKey = "chat-precheck-" + UUID.randomUUID();
        mvc.perform(
                        post(CHAT_URL)
                                .header("Idempotency-Key", idemKey)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payload))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("USER_CREDENTIAL_UNAVAILABLE"));

        assertEquals(
                0L,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.operation_receipts", Long.class));
        assertEquals(
                0L,
                jdbc.queryForObject("SELECT count(*) FROM contextflow.ai_requests", Long.class));

        // Install PAID credential -> retry with SAME Idempotency-Key succeeds with 202
        insertUserCredential("PAID");
        MvcResult accepted =
                mvc.perform(
                                post(CHAT_URL)
                                        .header("Idempotency-Key", idemKey)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(payload))
                        .andExpect(status().isAccepted())
                        .andExpect(jsonPath("$.status").value("ACCEPTED"))
                        .andExpect(jsonPath("$.effectivePrivacyTierPlanned").value("PAID"))
                        .andExpect(
                                jsonPath("$.createdAt").value(org.hamcrest.Matchers.endsWith("Z")))
                        .andReturn();

        JsonNode body =
                json.readTree(accepted.getResponse().getContentAsString(StandardCharsets.UTF_8));
        UUID requestId = UUID.fromString(body.get("requestId").asText());
        assertEquals(
                "/api/v1/ai/requests/" + requestId + "/events", body.get("eventsUrl").asText());
        assertEquals("/api/v1/ai/requests/" + requestId, body.get("statusUrl").asText());
        assertEquals(
                "/api/v1/ai/requests/" + requestId + "/cancel", body.get("cancelUrl").asText());

        // DB invariants for ai_requests & initial event
        var reqRow =
                jdbc.queryForMap(
                        "SELECT status, last_event_id, queued_input IS NOT NULL AS has_queued FROM contextflow.ai_requests WHERE id = ?",
                        requestId);
        assertEquals("ACCEPTED", reqRow.get("status"));
        assertEquals(1L, reqRow.get("last_event_id"));
        assertEquals(true, reqRow.get("has_queued"));

        String firstEventType =
                jdbc.queryForObject(
                        "SELECT event_type FROM contextflow.ai_request_events WHERE request_id = ? AND event_id = 1",
                        String.class,
                        requestId);
        assertEquals("request.accepted", firstEventType);
    }

    @Test
    void enforcesSingleSlotPerRouteAndIdempotentReplayOrConflict() throws Exception {
        insertUserCredential("PAID");
        String payload = chatPayload(projectId, convId, stageId, "First prompt");
        String idemKey1 = "slot-" + UUID.randomUUID();

        MvcResult first =
                mvc.perform(
                                post(CHAT_URL)
                                        .header("Idempotency-Key", idemKey1)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(payload))
                        .andExpect(status().isAccepted())
                        .andReturn();
        String reqId1 =
                json.readTree(first.getResponse().getContentAsString(StandardCharsets.UTF_8))
                        .get("requestId")
                        .asText();

        // Same key + same payload -> replay 202 with same requestId
        mvc.perform(
                        post(CHAT_URL)
                                .header("Idempotency-Key", idemKey1)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payload))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.requestId").value(reqId1));

        // Same key + different payload -> 409 IDEMPOTENCY_KEY_REUSED
        String differentPayload = chatPayload(projectId, convId, stageId, "Edited prompt");
        mvc.perform(
                        post(CHAT_URL)
                                .header("Idempotency-Key", idemKey1)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(differentPayload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("IDEMPOTENCY_KEY_REUSED"));

        // Different key on same active stage -> 409 CHAT_REQUEST_IN_PROGRESS
        mvc.perform(
                        post(CHAT_URL)
                                .header("Idempotency-Key", "slot-2-" + UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(differentPayload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CHAT_REQUEST_IN_PROGRESS"));

        // Different conversation in same project runs in parallel -> 202 Accepted
        UUID conv2 = UUID.randomUUID();
        UUID stage2 = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.conversations (id, project_id, title) VALUES (?, ?, 'Conv 2')",
                conv2,
                projectId);
        jdbc.update(
                "INSERT INTO contextflow.main_stages (id, project_id, conversation_id, stage_order, title) VALUES (?, ?, ?, 1, 'Main 1')",
                stage2,
                projectId,
                conv2);
        epochBootstrap.initializeForMainStage(projectId, conv2, stage2);

        mvc.perform(
                        post(CHAT_URL)
                                .header("Idempotency-Key", "conv2-" + UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(chatPayload(projectId, conv2, stage2, "Parallel")))
                .andExpect(status().isAccepted());
    }

    @Test
    void concurrentDuplicatePostWithSameIdempotencyKeyResolvesToSameAcceptedResponse()
            throws Exception {
        insertUserCredential("PAID");
        String payload = chatPayload(projectId, convId, stageId, "Concurrent prompt");
        String idemKey = "concurrent-" + UUID.randomUUID();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try (var pool = Executors.newFixedThreadPool(2)) {
            var f1 = pool.submit(() -> postSynchronized(idemKey, payload, ready, start));
            var f2 = pool.submit(() -> postSynchronized(idemKey, payload, ready, start));
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            MvcResult r1 = f1.get(15, TimeUnit.SECONDS);
            MvcResult r2 = f2.get(15, TimeUnit.SECONDS);
            assertEquals(202, r1.getResponse().getStatus());
            assertEquals(202, r2.getResponse().getStatus());
            String id1 =
                    json.readTree(r1.getResponse().getContentAsString()).get("requestId").asText();
            String id2 =
                    json.readTree(r2.getResponse().getContentAsString()).get("requestId").asText();
            assertEquals(id1, id2);
        }
    }

    @Test
    void concurrentArchiveAndChatOnlyAllowOneMutationToCommit() throws Exception {
        insertUserCredential("PAID");
        String payload = chatPayload(projectId, convId, stageId, "Archive race");
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var chat = pool.submit(() -> postSynchronized("archive-race", payload, ready, start));
            var archive =
                    pool.submit(() -> {
                        ready.countDown();
                        start.await(5, TimeUnit.SECONDS);
                        return mvc.perform(
                                        patch(
                                                        "/api/v1/projects/{projectId}/conversations/{conversationId}",
                                                        projectId,
                                                        convId)
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content("{\"status\":\"ARCHIVED\"}"))
                                .andReturn();
                    });
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            var chatResponse = chat.get(15, TimeUnit.SECONDS).getResponse();
            var archiveResponse = archive.get(15, TimeUnit.SECONDS).getResponse();
            String state =
                    jdbc.queryForObject(
                            "SELECT status FROM contextflow.conversations WHERE id = ?",
                            String.class,
                            convId);
            Integer requests =
                    jdbc.queryForObject(
                            "SELECT count(*) FROM contextflow.ai_requests WHERE conversation_id = ?",
                            Integer.class,
                            convId);
            if (chatResponse.getStatus() == 202) {
                assertEquals(409, archiveResponse.getStatus());
                assertEquals(
                        "CHAT_REQUEST_IN_PROGRESS",
                        json.readTree(archiveResponse.getContentAsString())
                                .at("/error/code")
                                .asText());
                assertEquals("ACTIVE", state);
                assertEquals(1, requests);
            } else {
                assertEquals(409, chatResponse.getStatus());
                assertEquals(
                        "CHAT_SCOPE_LOCKED",
                        json.readTree(chatResponse.getContentAsString())
                                .at("/error/code")
                                .asText());
                assertEquals(200, archiveResponse.getStatus());
                assertEquals("ARCHIVED", state);
                assertEquals(0, requests);
            }
        }
    }

    private MvcResult postSynchronized(
            String idemKey, String payload, CountDownLatch ready, CountDownLatch start)
            throws Exception {
        ready.countDown();
        start.await(5, TimeUnit.SECONDS);
        return mvc.perform(
                        post(CHAT_URL)
                                .header("Idempotency-Key", idemKey)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payload))
                .andReturn();
    }

    private String chatPayload(UUID pid, UUID cid, UUID sid, String text) throws Exception {
        return json.writeValueAsString(
                Map.of(
                        "projectId",
                        pid.toString(),
                        "conversationId",
                        cid.toString(),
                        "mainStageId",
                        sid.toString(),
                        "userContentBlocks",
                        List.of(Map.of("type", "TEXT", "text", text))));
    }

    private void insertUserCredential(String tier) {
        jdbc.update(
                """
                INSERT INTO contextflow.ai_credentials (
                    id, owner_scope, owner_user_id, credential_version, status, masked_label,
                    encrypted_secret, wrapped_dek, kek_version, declared_tier, verified_at
                )
                VALUES (?, 'USER', ?, 1, 'ACTIVE', '****test', 'x'::bytea, 'y'::bytea, 'v1', ?, now())
                """,
                UUID.randomUUID(),
                DEMO_USER,
                tier);
    }
}
