package com.contextflow.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.contextflow.ai.repository.AiRequestEventRecord;
import com.contextflow.ai.repository.AiRequestEventRepository;
import com.contextflow.ai.service.ContinuityEpochBootstrap;
import com.contextflow.ai.service.SseEventBroadcaster;
import com.contextflow.identity.demo.LocalDemoIdentity;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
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
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties",
            "contextflow.knowledge.outbox.scheduling-enabled=false",
            "contextflow.ai.worker.scheduling-enabled=false",
            "contextflow.ai.sse.heartbeat-seconds=1"
        })
@ActiveProfiles("local-demo")
@Testcontainers
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class ChatSseStreamingIntegrationTest {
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

    @LocalServerPort private int port;

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final ContinuityEpochBootstrap epochBootstrap;
    private final AiRequestEventRepository eventRepository;
    private final SseEventBroadcaster broadcaster;

    private final HttpClient http =
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private UUID projectId;
    private UUID convId;
    private UUID stageId;
    private UUID epochId;

    @BeforeEach
    void setup() {
        jdbc.update("DELETE FROM contextflow.projects");
        projectId = UUID.randomUUID();
        convId = UUID.randomUUID();
        stageId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.projects (id, owner_user_id, name) VALUES (?, ?, 'SseProj')",
                projectId,
                DEMO_USER);
        jdbc.update(
                "INSERT INTO contextflow.conversations (id, project_id, title) VALUES (?, ?, 'SseConv')",
                convId,
                projectId);
        jdbc.update(
                "INSERT INTO contextflow.main_stages (id, project_id, conversation_id, stage_order, title) VALUES (?, ?, ?, 1, 'Main 1')",
                stageId,
                projectId,
                convId);
        epochId = epochBootstrap.initializeForMainStage(projectId, convId, stageId);
    }

    @Test
    void streamsBacklogThenLiveWithoutGapsOrDuplicatesRespectsLastEventIdOverCursorAndCloses()
            throws Exception {
        UUID reqId = UUID.randomUUID();
        UUID workerToken = UUID.randomUUID();
        insertInProgressRequest(reqId, workerToken);
        jdbc.update(
                """
                INSERT INTO contextflow.ai_request_events (request_id, event_id, event_type, payload)
                VALUES (?, 1, 'request.accepted', '{"status":"ACCEPTED"}'::jsonb)
                """,
                reqId);
        eventRepository.appendWhileInProgress(
                reqId,
                workerToken,
                "assistant.started",
                "{\"requestId\":\"" + reqId + "\",\"effectivePrivacyTier\":\"PAID\"}");

        // Header Last-Event-ID=1 must take precedence over query cursor=2, so event 2 IS included
        HttpRequest request =
                HttpRequest.newBuilder(
                                URI.create(
                                        "http://127.0.0.1:"
                                                + port
                                                + "/api/v1/ai/requests/"
                                                + reqId
                                                + "/events?cursor=2"))
                        .header("Last-Event-ID", "1")
                        .GET()
                        .build();

        CompletableFuture<HttpResponse<java.io.InputStream>> responseFuture =
                http.sendAsync(request, HttpResponse.BodyHandlers.ofInputStream());

        HttpResponse<java.io.InputStream> response = responseFuture.get(10, TimeUnit.SECONDS);
        assertEquals(200, response.statusCode());
        assertThat(response.headers().firstValue("Cache-Control").orElse("")).contains("no-cache");
        assertEquals("no", response.headers().firstValue("X-Accel-Buffering").orElse(""));

        // Publish live events after SSE subscription is established
        Thread.sleep(150);
        eventRepository.appendWhileInProgress(
                reqId,
                workerToken,
                "assistant.delta",
                "{\"requestId\":\"" + reqId + "\",\"text\":\"Hello live\"}");
        // Wait past 1s heartbeat interval to ensure keep-alive comment is emitted on live stream
        Thread.sleep(1200);
        jdbc.update(
                """
                UPDATE contextflow.ai_requests
                SET status = 'COMPLETED', finished_at = now(), queued_input = NULL,
                    worker_token = NULL, lease_expires_at = NULL, last_event_id = last_event_id + 1
                WHERE id = ?
                """,
                reqId);
        jdbc.update(
                """
                INSERT INTO contextflow.ai_request_events (request_id, event_id, event_type, payload)
                VALUES (?, 4, 'assistant.completed', ?::jsonb)
                """,
                reqId,
                "{\"requestId\":\"" + reqId + "\",\"finishReason\":\"STOP\"}");
        broadcaster.publish(
                AiRequestEventRecord.builder()
                        .requestId(reqId)
                        .eventId(4L)
                        .eventType("assistant.completed")
                        .payloadJson("{\"requestId\":\"" + reqId + "\",\"finishReason\":\"STOP\"}")
                        .build());

        List<String> lines = new ArrayList<>();
        try (BufferedReader reader =
                new BufferedReader(
                        new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        }
        String fullBody = String.join("\n", lines);
        assertThat(fullBody).contains("id:2").contains("event:assistant.started");
        assertThat(fullBody).contains("id:3").contains("event:assistant.delta");
        assertThat(fullBody).contains("id:4").contains("event:assistant.completed");
        assertThat(fullBody).doesNotContain("id:1\n");
        assertThat(fullBody).contains("keep-alive");
        assertFalse(fullBody.contains("thought_signature"));
        assertFalse(fullBody.contains("native_output_steps"));
        assertFalse(fullBody.contains("AIzaSy"));
    }

    @Test
    void validatesCursorRangesExpiredTtlProjectDeletingAndNotFound() throws Exception {
        UUID activeReq = UUID.randomUUID();
        UUID workerToken = UUID.randomUUID();
        insertInProgressRequest(activeReq, workerToken);
        jdbc.update(
                """
                INSERT INTO contextflow.ai_request_events (request_id, event_id, event_type, payload)
                VALUES (?, 1, 'request.accepted', '{"status":"ACCEPTED"}'::jsonb)
                """,
                activeReq);

        // Non-numeric cursor -> 400 INVALID_SSE_CURSOR
        assertProblem(activeReq, "?cursor=abc", null, 400, "INVALID_SSE_CURSOR");
        // Negative cursor -> 400 INVALID_SSE_CURSOR
        assertProblem(activeReq, "?cursor=-1", null, 400, "INVALID_SSE_CURSOR");
        // Cursor > last_event_id -> 400 INVALID_SSE_CURSOR
        assertProblem(activeReq, "?cursor=5", null, 400, "INVALID_SSE_CURSOR");
        // Unknown request -> 404 RESOURCE_NOT_FOUND
        assertProblem(UUID.randomUUID(), "", null, 404, "RESOURCE_NOT_FOUND");

        // Expired terminal > 24h -> 410 SSE_CURSOR_EXPIRED
        UUID expiredReq = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.ai_requests (
                    id, user_id, project_id, conversation_id, main_stage_id, epoch_id,
                    idempotency_key, payload_hash, correlation_id, status, last_event_id, finished_at
                )
                VALUES (?, ?, ?, ?, ?, ?, 'sse-expired', decode(repeat('ef', 32), 'hex'), ?, 'COMPLETED', 1, now() - interval '25 hours')
                """,
                expiredReq,
                DEMO_USER,
                projectId,
                convId,
                stageId,
                epochId,
                UUID.randomUUID());
        jdbc.update(
                """
                INSERT INTO contextflow.ai_request_events (request_id, event_id, event_type, payload)
                VALUES (?, 1, 'assistant.completed', '{"finishReason":"STOP"}'::jsonb)
                """,
                expiredReq);
        assertProblem(expiredReq, "?cursor=0", null, 410, "SSE_CURSOR_EXPIRED");

        // Deleting project -> 409 PROJECT_DELETING
        jdbc.update("UPDATE contextflow.projects SET status = 'DELETING' WHERE id = ?", projectId);
        assertProblem(activeReq, "?cursor=0", null, 409, "PROJECT_DELETING");
    }

    @Test
    void clientDisconnectDoesNotCancelActiveRequest() throws Exception {
        UUID reqId = UUID.randomUUID();
        UUID workerToken = UUID.randomUUID();
        insertInProgressRequest(reqId, workerToken);
        jdbc.update(
                """
                INSERT INTO contextflow.ai_request_events (request_id, event_id, event_type, payload)
                VALUES (?, 1, 'request.accepted', '{"status":"ACCEPTED"}'::jsonb)
                """,
                reqId);

        HttpRequest request =
                HttpRequest.newBuilder(
                                URI.create(
                                        "http://127.0.0.1:"
                                                + port
                                                + "/api/v1/ai/requests/"
                                                + reqId
                                                + "/events"))
                        .GET()
                        .build();
        HttpResponse<java.io.InputStream> response =
                http.send(request, HttpResponse.BodyHandlers.ofInputStream());
        assertEquals(200, response.statusCode());
        response.body().close();
        Thread.sleep(200);

        assertEquals(
                "IN_PROGRESS",
                jdbc.queryForObject(
                        "SELECT status FROM contextflow.ai_requests WHERE id = ?",
                        String.class,
                        reqId));
    }

    private void insertInProgressRequest(UUID reqId, UUID workerToken) {
        jdbc.update(
                """
                INSERT INTO contextflow.ai_requests (
                    id, user_id, project_id, conversation_id, main_stage_id, epoch_id,
                    idempotency_key, payload_hash, correlation_id, status,
                    queued_input, worker_token, lease_expires_at, last_event_id
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, decode(repeat('ab', 32), 'hex'), ?, 'IN_PROGRESS',
                        '{}'::jsonb, ?, now() + interval '90 seconds', 1)
                """,
                reqId,
                DEMO_USER,
                projectId,
                convId,
                stageId,
                epochId,
                "sse-" + reqId,
                UUID.randomUUID(),
                workerToken);
    }

    private void assertProblem(
            UUID reqId, String query, String lastEventId, int expectedStatus, String expectedCode)
            throws Exception {
        HttpRequest.Builder builder =
                HttpRequest.newBuilder(
                                URI.create(
                                        "http://127.0.0.1:"
                                                + port
                                                + "/api/v1/ai/requests/"
                                                + reqId
                                                + "/events"
                                                + query))
                        .GET();
        if (lastEventId != null) {
            builder.header("Last-Event-ID", lastEventId);
        }
        HttpResponse<String> res = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(expectedStatus, res.statusCode());
        JsonNode root = json.readTree(res.body());
        assertEquals(expectedCode, root.get("error").get("code").asText());
        assertTrue(res.headers().firstValue("X-Correlation-Id").isPresent());
    }
}
