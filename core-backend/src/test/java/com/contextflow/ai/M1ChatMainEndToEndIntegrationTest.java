package com.contextflow.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

import com.contextflow.ai.client.AiStreamClient;
import com.contextflow.ai.client.AiStreamClient.AiStreamListener;
import com.contextflow.ai.client.InternalStreamInput;
import com.contextflow.ai.client.InternalStreamOutcome;
import com.contextflow.ai.client.InternalStreamPayloads.InternalUsagePayload;
import com.contextflow.ai.client.InternalStreamPayloads.ProviderDispatchedPayload;
import com.contextflow.credential.client.AiCredentialVerifyClient;
import com.contextflow.credential.dto.CredentialVerifyResponse;
import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.knowledge.dto.EmbeddingBatchResponse;
import com.contextflow.knowledge.dto.EmbeddingUsageDto;
import com.contextflow.knowledge.port.EmbeddingClient;
import com.contextflow.knowledge.worker.EmbeddingOutboxWorker;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties",
            "contextflow.knowledge.outbox.scheduling-enabled=false",
            "contextflow.knowledge.outbox.platform-embedding-credential=e2e-plat-key",
            "contextflow.ai.worker.scheduling-enabled=true",
            "contextflow.ai.worker.poll-delay-ms=100"
        })
@ActiveProfiles("local-demo")
@Testcontainers
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class M1ChatMainEndToEndIntegrationTest {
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

    @LocalServerPort private int port;

    private final ObjectMapper json;
    private final JdbcTemplate jdbc;
    private final EmbeddingOutboxWorker outboxWorker;

    @MockitoBean private AiCredentialVerifyClient verifyClient;
    @MockitoBean private AiStreamClient aiStreamClient;
    @MockitoBean private EmbeddingClient embeddingClient;

    private final HttpClient http =
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @BeforeEach
    void cleanup() {
        jdbc.update("DELETE FROM contextflow.ai_usage_records");
        jdbc.update("DELETE FROM contextflow.ai_execution_audits");
        jdbc.update("DELETE FROM contextflow.user_usage_counters");
        jdbc.update("DELETE FROM contextflow.operation_receipts");
        jdbc.update("DELETE FROM contextflow.ai_credentials");
        jdbc.update("DELETE FROM contextflow.projects");
    }

    @Test
    void fullMilestone1ChatMainJourneyEndToEnd() throws Exception {
        // 1. Verify + Save FREE User Credential -> Disclosure required -> Acknowledge
        when(verifyClient.verify(anyString(), any()))
                .thenReturn(new CredentialVerifyResponse(true, Instant.now(), null, "NOT_TESTED"));
        when(embeddingClient.embedBatch(any(), anyString()))
                .thenReturn(
                        EmbeddingBatchResponse.builder()
                                .dispatched(true)
                                .occurredAt(Instant.now())
                                .completedAt(Instant.now())
                                .vectors(List.of(unitVector1536()))
                                .usageStatus("AVAILABLE")
                                .usage(new EmbeddingUsageDto(15L, 0L, 15L, 0L, 0L))
                                .build());

        postJson(
                "/api/v1/me/credential/verify",
                Map.of("apiKey", "AIzaSy-e2e-user-key-123456"),
                200);
        JsonNode credStatus =
                putJson(
                        "/api/v1/me/credential",
                        Map.of("apiKey", "AIzaSy-e2e-user-key-123456", "declaredTier", "PAID"),
                        200);
        assertTrue(credStatus.get("disclosureRequired").asBoolean());
        UUID credId = UUID.fromString(credStatus.get("credentialId").asText());
        long credVersion = credStatus.get("credentialVersion").asLong();

        // 2. Create Project + Conversation (with Main 1 + Continuity Epoch from
        // task_model_registry)
        JsonNode project = postJson("/api/v1/projects", Map.of("name", "M1 E2E Project"), 201);
        UUID projectId = UUID.fromString(project.get("id").asText());

        JsonNode conv =
                postJson(
                        "/api/v1/projects/" + projectId + "/conversations",
                        Map.of("title", "M1 E2E Conversation"),
                        201);
        UUID convId = UUID.fromString(conv.get("id").asText());
        UUID stageId = UUID.fromString(conv.get("mainStageId").asText());

        // Attempting chat BEFORE privacy acknowledgement must fail 422 DISCLOSURE_REQUIRED
        Map<String, Object> turn1Body =
                Map.of(
                        "projectId",
                        projectId.toString(),
                        "conversationId",
                        convId.toString(),
                        "mainStageId",
                        stageId.toString(),
                        "userContentBlocks",
                        List.of(Map.of("type", "TEXT", "text", "Tom tat kien truc M1")));
        JsonNode blocked = postChatWithIdempotency("e2e-before-ack", turn1Body, 422);
        assertEquals("DISCLOSURE_REQUIRED", blocked.get("error").get("code").asText());

        postJson(
                "/api/v1/me/privacy-acknowledgements",
                Map.of(
                        "credentialId",
                        credId.toString(),
                        "credentialVersion",
                        credVersion,
                        "disclosureVersion",
                        "v1",
                        "scope",
                        "WORKSPACE_OPERATION"),
                201);

        // 3. Submit Turn #1 -> Idempotent replay -> Conflict on payload mismatch
        CountDownLatch turn1FirstChunkReady = new CountDownLatch(1);
        CountDownLatch turn1ReleaseTail = new CountDownLatch(1);
        String firstChunk =
                "Phan dau cua phan hoi M1 ".repeat(10); // > 200 chars -> immediate flush
        String secondChunk = "va phan cuoi hoan tat.";
        String turn1Reply = firstChunk + secondChunk;

        doAnswer(
                        inv -> {
                            InternalStreamInput input = inv.getArgument(1);
                            AiStreamListener l = inv.getArgument(3);
                            l.onDispatched(
                                    new ProviderDispatchedPayload(
                                            input.getCorrelationId(),
                                            input.getProviderCallId(),
                                            Instant.now(),
                                            "e2e-prov-1"));
                            l.onDelta(firstChunk);
                            turn1FirstChunkReady.countDown();
                            assertTrue(turn1ReleaseTail.await(10, TimeUnit.SECONDS));
                            l.onDelta(secondChunk);
                            return InternalStreamOutcome.builder()
                                    .completed(true)
                                    .dispatched(true)
                                    .occurredAt(Instant.now())
                                    .completedAt(Instant.now())
                                    .providerRequestId("e2e-prov-1")
                                    .assistantText(turn1Reply)
                                    .nativeOutputSteps(
                                            List.of(Map.of("role", "model", "text", turn1Reply)))
                                    .finishReason("STOP")
                                    .usageStatus("AVAILABLE")
                                    .usage(new InternalUsagePayload(80L, 30L, 110L, 0L, 0L))
                                    .build();
                        })
                .when(aiStreamClient)
                .streamChat(any(), any(), anyString(), any());

        JsonNode accepted1 = postChatWithIdempotency("e2e-turn-1", turn1Body, 202);
        UUID req1 = UUID.fromString(accepted1.get("requestId").asText());

        JsonNode replay1 = postChatWithIdempotency("e2e-turn-1", turn1Body, 202);
        assertEquals(req1.toString(), replay1.get("requestId").asText());

        Map<String, Object> alteredBody =
                Map.of(
                        "projectId",
                        projectId.toString(),
                        "conversationId",
                        convId.toString(),
                        "mainStageId",
                        stageId.toString(),
                        "userContentBlocks",
                        List.of(Map.of("type", "TEXT", "text", "Payload khac")));
        JsonNode reusedKey = postChatWithIdempotency("e2e-turn-1", alteredBody, 409);
        assertEquals("IDEMPOTENCY_KEY_REUSED", reusedKey.get("error").get("code").asText());

        // 4. Connect SSE #1, read through first assistant.delta, disconnect & reconnect via
        // Last-Event-ID
        assertTrue(turn1FirstChunkReady.await(10, TimeUnit.SECONDS));
        String deltaEventId = null;
        HttpRequest sseReq1 =
                HttpRequest.newBuilder(url("/api/v1/ai/requests/" + req1 + "/events"))
                        .GET()
                        .build();
        HttpResponse<java.io.InputStream> sseRes1 =
                http.send(sseReq1, HttpResponse.BodyHandlers.ofInputStream());
        assertEquals(200, sseRes1.statusCode());
        try (BufferedReader reader =
                new BufferedReader(new InputStreamReader(sseRes1.body(), StandardCharsets.UTF_8))) {
            String lastId = null;
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("id:")) {
                    lastId = line.substring(3).trim();
                } else if (line.equals("event:assistant.delta")) {
                    deltaEventId = lastId;
                    break;
                }
            }
        }
        assertNotNull(deltaEventId);

        // Reconnect using Last-Event-ID and release stream tail
        turn1ReleaseTail.countDown();
        HttpRequest sseReq2 =
                HttpRequest.newBuilder(url("/api/v1/ai/requests/" + req1 + "/events"))
                        .header("Last-Event-ID", deltaEventId)
                        .GET()
                        .build();
        HttpResponse<String> sseRes2 = http.send(sseReq2, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, sseRes2.statusCode());
        assertFalse(sseRes2.body().contains("id:" + deltaEventId + "\n"));
        assertThat(sseRes2.body()).contains("event:assistant.completed");
        assertThat(sseRes2.body()).contains(secondChunk);

        // 5. Verify committed Turn #1 + Auto-KB Outbox indexing
        JsonNode turnsPage1 =
                getJson("/api/v1/projects/" + projectId + "/stages/" + stageId + "/turns", 200);
        assertEquals(1, turnsPage1.get("items").size());
        assertEquals(1L, turnsPage1.get("items").get(0).get("sequenceNo").asLong());
        assertEquals(1, outboxWorker.processNextBatch().getCompletedCount());

        // 6. Multi-turn #2 -> Turn #1 present in compiled continuity & commits as sequenceNo = 2
        AtomicReference<InternalStreamInput> turn2Input = new AtomicReference<>();
        doAnswer(
                        inv -> {
                            InternalStreamInput input = inv.getArgument(1);
                            turn2Input.set(input);
                            AiStreamListener l = inv.getArgument(3);
                            l.onDispatched(
                                    new ProviderDispatchedPayload(
                                            input.getCorrelationId(),
                                            input.getProviderCallId(),
                                            Instant.now(),
                                            "e2e-prov-2"));
                            l.onDelta("Phan hoi luot 2.");
                            return InternalStreamOutcome.builder()
                                    .completed(true)
                                    .dispatched(true)
                                    .occurredAt(Instant.now())
                                    .completedAt(Instant.now())
                                    .providerRequestId("e2e-prov-2")
                                    .assistantText("Phan hoi luot 2.")
                                    .nativeOutputSteps(
                                            List.of(
                                                    Map.of(
                                                            "role",
                                                            "model",
                                                            "text",
                                                            "Phan hoi luot 2.")))
                                    .finishReason("STOP")
                                    .usageStatus("AVAILABLE")
                                    .usage(new InternalUsagePayload(120L, 20L, 140L, 0L, 0L))
                                    .build();
                        })
                .when(aiStreamClient)
                .streamChat(any(), any(), anyString(), any());

        Map<String, Object> turn2Body =
                Map.of(
                        "projectId",
                        projectId.toString(),
                        "conversationId",
                        convId.toString(),
                        "mainStageId",
                        stageId.toString(),
                        "userContentBlocks",
                        List.of(Map.of("type", "TEXT", "text", "Cau hoi tiep theo")));
        JsonNode accepted2 = postChatWithIdempotency("e2e-turn-2", turn2Body, 202);
        UUID req2 = UUID.fromString(accepted2.get("requestId").asText());

        HttpResponse<String> sseTurn2 =
                http.send(
                        HttpRequest.newBuilder(url("/api/v1/ai/requests/" + req2 + "/events"))
                                .GET()
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(200, sseTurn2.statusCode());
        assertThat(sseTurn2.body()).contains("event:assistant.completed");
        assertNotNull(turn2Input.get());
        assertFalse(turn2Input.get().getPrompt().getContinuity().isEmpty());

        JsonNode turnsPage2 =
                getJson("/api/v1/projects/" + projectId + "/stages/" + stageId + "/turns", 200);
        assertEquals(2, turnsPage2.get("items").size());

        // 7. Usage Summary reflects executed calls
        JsonNode summary = getJson("/api/v1/me/usage-summary", 200);
        assertTrue(summary.get("totalTokens").asLong() >= 220L);
        assertTrue(summary.get("totalRequests").asLong() >= 3L);

        // 8. Cancel flow on Turn #3 -> idempotent cancel & ZERO Turn #3 committed
        CountDownLatch turn3InStream = new CountDownLatch(1);
        CountDownLatch turn3AbortWait = new CountDownLatch(1);
        doAnswer(
                        inv -> {
                            turn3InStream.countDown();
                            turn3AbortWait.await(5, TimeUnit.SECONDS);
                            return InternalStreamOutcome.builder().aborted(true).build();
                        })
                .when(aiStreamClient)
                .streamChat(any(), any(), anyString(), any());
        Map<String, Object> turn3Body =
                Map.of(
                        "projectId",
                        projectId.toString(),
                        "conversationId",
                        convId.toString(),
                        "mainStageId",
                        stageId.toString(),
                        "userContentBlocks",
                        List.of(Map.of("type", "TEXT", "text", "Se bi huy")));
        JsonNode accepted3 = postChatWithIdempotency("e2e-turn-3", turn3Body, 202);
        UUID req3 = UUID.fromString(accepted3.get("requestId").asText());
        assertTrue(turn3InStream.await(10, TimeUnit.SECONDS));

        JsonNode cancelFirst = postJson("/api/v1/ai/requests/" + req3 + "/cancel", Map.of(), 200);
        assertEquals("CANCELLED", cancelFirst.get("status").asText());
        assertFalse(cancelFirst.get("alreadyTerminal").asBoolean());
        turn3AbortWait.countDown();

        JsonNode cancelSecond = postJson("/api/v1/ai/requests/" + req3 + "/cancel", Map.of(), 200);
        assertTrue(cancelSecond.get("alreadyTerminal").asBoolean());

        JsonNode status3 = getJson("/api/v1/ai/requests/" + req3, 200);
        assertEquals("CANCELLED", status3.get("status").asText());
        assertEquals(
                2L,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.turns WHERE main_stage_id = ?",
                        Long.class,
                        stageId));
    }

    private URI url(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }

    private JsonNode getJson(String path, int expectedStatus) throws Exception {
        HttpResponse<String> res =
                http.send(
                        HttpRequest.newBuilder(url(path)).GET().build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(expectedStatus, res.statusCode(), res.body());
        return json.readTree(res.body());
    }

    private JsonNode postJson(String path, Object body, int expectedStatus) throws Exception {
        HttpResponse<String> res =
                http.send(
                        HttpRequest.newBuilder(url(path))
                                .header("Content-Type", "application/json")
                                .POST(
                                        HttpRequest.BodyPublishers.ofString(
                                                json.writeValueAsString(body)))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(expectedStatus, res.statusCode(), res.body());
        return json.readTree(res.body());
    }

    private JsonNode putJson(String path, Object body, int expectedStatus) throws Exception {
        HttpResponse<String> res =
                http.send(
                        HttpRequest.newBuilder(url(path))
                                .header("Content-Type", "application/json")
                                .PUT(
                                        HttpRequest.BodyPublishers.ofString(
                                                json.writeValueAsString(body)))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(expectedStatus, res.statusCode(), res.body());
        return json.readTree(res.body());
    }

    private JsonNode postChatWithIdempotency(String key, Object body, int expectedStatus)
            throws Exception {
        HttpResponse<String> res =
                http.send(
                        HttpRequest.newBuilder(url("/api/v1/ai/chat-requests"))
                                .header("Content-Type", "application/json")
                                .header("Idempotency-Key", key)
                                .POST(
                                        HttpRequest.BodyPublishers.ofString(
                                                json.writeValueAsString(body)))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(expectedStatus, res.statusCode(), res.body());
        return json.readTree(res.body());
    }

    private static List<Double> unitVector1536() {
        List<Double> v = new ArrayList<>(1536);
        for (int i = 0; i < 1536; i++) {
            v.add(i == 0 ? 1.0 : 0.0);
        }
        return v;
    }
}
