package com.contextflow.ai;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.ai.service.ActiveStreamCancelRegistry;
import com.contextflow.ai.service.ContinuityEpochBootstrap;
import com.contextflow.identity.demo.LocalDemoIdentity;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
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
class ChatStatusAndCancelIntegrationTest {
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
    private final ActiveStreamCancelRegistry cancelRegistry;

    private UUID projectId;
    private UUID convId;
    private UUID stageId;
    private UUID otherUserId;

    @BeforeEach
    void setup() {
        jdbc.update("DELETE FROM contextflow.operation_receipts");
        jdbc.update("DELETE FROM contextflow.ai_credentials");
        jdbc.update("DELETE FROM contextflow.projects");
        jdbc.update("DELETE FROM contextflow.users WHERE id <> ?", DEMO_USER);

        otherUserId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.users (id, email, display_name) VALUES (?, 'other-sc@cf.local', 'Other')",
                otherUserId);

        projectId = UUID.randomUUID();
        convId = UUID.randomUUID();
        stageId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.projects (id, owner_user_id, name) VALUES (?, ?, 'StatusCancel')",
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
        jdbc.update(
                """
                INSERT INTO contextflow.ai_credentials (
                    id, owner_scope, owner_user_id, credential_version, status, masked_label,
                    encrypted_secret, wrapped_dek, kek_version, declared_tier, verified_at
                )
                VALUES (?, 'USER', ?, 1, 'ACTIVE', '****test', 'x'::bytea, 'y'::bytea, 'v1', 'PAID', now())
                """,
                UUID.randomUUID(),
                DEMO_USER);
    }

    @Test
    void getStatusReturnsContractShapeAndEnforcesOwnershipAndProjectDeleting() throws Exception {
        UUID requestId = acceptChat("Check status");

        mvc.perform(get("/api/v1/ai/requests/{id}", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId").value(requestId.toString()))
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.turnId").value(nullValue()))
                .andExpect(jsonPath("$.lastEventId").value(1))
                .andExpect(jsonPath("$.errorCode").value(nullValue()))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.finishedAt").value(nullValue()));

        // Missing / other user's request -> 404
        mvc.perform(get("/api/v1/ai/requests/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));

        UUID foreignProject = UUID.randomUUID();
        UUID foreignConv = UUID.randomUUID();
        UUID foreignStage = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.projects (id, owner_user_id, name) VALUES (?, ?, 'FP')",
                foreignProject,
                otherUserId);
        jdbc.update(
                "INSERT INTO contextflow.conversations (id, project_id, title) VALUES (?, ?, 'FC')",
                foreignConv,
                foreignProject);
        jdbc.update(
                "INSERT INTO contextflow.main_stages (id, project_id, conversation_id, stage_order, title) VALUES (?, ?, ?, 1, 'FS')",
                foreignStage,
                foreignProject,
                foreignConv);
        UUID foreignEpoch =
                epochBootstrap.initializeForMainStage(foreignProject, foreignConv, foreignStage);
        UUID foreignReq = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.ai_requests (
                    id, user_id, project_id, conversation_id, main_stage_id, epoch_id,
                    idempotency_key, payload_hash, correlation_id, status, queued_input
                )
                VALUES (?, ?, ?, ?, ?, ?, 'f-key', decode(repeat('ab', 32), 'hex'), ?, 'ACCEPTED', '{}'::jsonb)
                """,
                foreignReq,
                otherUserId,
                foreignProject,
                foreignConv,
                foreignStage,
                foreignEpoch,
                UUID.randomUUID());
        mvc.perform(get("/api/v1/ai/requests/{id}", foreignReq)).andExpect(status().isNotFound());

        // Mark completed with turn -> turnId and finishedAt present
        UUID turnId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.turns (
                    id, project_id, conversation_id, main_stage_id, request_id,
                    sequence_no, user_content_blocks, assistant_text
                )
                VALUES (?, ?, ?, ?, ?, 1, '[{"type":"TEXT","text":"Q"}]'::jsonb, 'Ans')
                """,
                turnId,
                projectId,
                convId,
                stageId,
                requestId);
        jdbc.update(
                """
                UPDATE contextflow.ai_requests
                SET status = 'COMPLETED', finished_at = now(), queued_input = NULL,
                    worker_token = NULL, lease_expires_at = NULL, last_event_id = 4
                WHERE id = ?
                """,
                requestId);

        mvc.perform(get("/api/v1/ai/requests/{id}", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.turnId").value(turnId.toString()))
                .andExpect(jsonPath("$.lastEventId").value(4))
                .andExpect(jsonPath("$.finishedAt").isNotEmpty());

        // Project DELETING -> 409 PROJECT_DELETING
        jdbc.update("UPDATE contextflow.projects SET status = 'DELETING' WHERE id = ?", projectId);
        mvc.perform(get("/api/v1/ai/requests/{id}", requestId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("PROJECT_DELETING"));
    }

    @Test
    void cancelsOpenRequestIdempotentlyAbortsStreamAndReleasesRouteSlot() throws Exception {
        UUID requestId = acceptChat("Cancel me");
        AtomicBoolean aborted = new AtomicBoolean(false);
        var handle = cancelRegistry.register(requestId, () -> aborted.set(true));

        try {
            mvc.perform(post("/api/v1/ai/requests/{id}/cancel", requestId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.requestId").value(requestId.toString()))
                    .andExpect(jsonPath("$.status").value("CANCELLED"))
                    .andExpect(jsonPath("$.alreadyTerminal").value(false));
            assertTrue(aborted.get());
        } finally {
            cancelRegistry.unregister(requestId, handle);
        }

        String reason =
                jdbc.queryForObject(
                        "SELECT payload ->> 'reason' FROM contextflow.ai_request_events WHERE request_id = ? AND event_id = 2",
                        String.class,
                        requestId);
        assertEquals("USER_CANCELLED", reason);

        // Repeated cancel -> alreadyTerminal = true, event count remains 2
        mvc.perform(post("/api/v1/ai/requests/{id}/cancel", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.alreadyTerminal").value(true));
        assertEquals(
                2L,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.ai_request_events WHERE request_id = ?",
                        Long.class,
                        requestId));

        // Slot released -> new request accepted on same stage
        UUID secondId = acceptChat("After cancel");
        jdbc.update(
                """
                UPDATE contextflow.ai_requests
                SET status = 'COMPLETED', finished_at = now(), queued_input = NULL,
                    worker_token = NULL, lease_expires_at = NULL
                WHERE id = ?
                """,
                secondId);

        // Cancel on already COMPLETED -> status COMPLETED, alreadyTerminal = true
        mvc.perform(post("/api/v1/ai/requests/{id}/cancel", secondId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId").value(secondId.toString()))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.alreadyTerminal").value(true));
    }

    private UUID acceptChat(String text) throws Exception {
        String body =
                json.writeValueAsString(
                        Map.of(
                                "projectId",
                                projectId.toString(),
                                "conversationId",
                                convId.toString(),
                                "mainStageId",
                                stageId.toString(),
                                "userContentBlocks",
                                List.of(Map.of("type", "TEXT", "text", text))));
        String res =
                mvc.perform(
                                post("/api/v1/ai/chat-requests")
                                        .header("Idempotency-Key", "k-" + UUID.randomUUID())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body))
                        .andExpect(status().isAccepted())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);
        JsonNode node = json.readTree(res);
        return UUID.fromString(node.get("requestId").asText());
    }
}
