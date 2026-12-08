package com.contextflow.ai.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.ai.service.ChatBackgroundWorker;
import com.contextflow.credential.crypto.EnvelopeCryptoService;
import com.contextflow.knowledge.dto.OutboxBatchOutcome;
import com.contextflow.knowledge.worker.EmbeddingOutboxWorker;
import com.contextflow.project.deletion.worker.DeletionCondensationRunner;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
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
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@Tag("live-smoke")
@EnabledIfEnvironmentVariable(named = "AI_SERVICE_MOCK", matches = "true")
@SpringBootTest(
        properties = {
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties",
            "contextflow.ai.worker.scheduling-enabled=false",
            "contextflow.knowledge.outbox.scheduling-enabled=false"
        })
@AutoConfigureMockMvc
@ActiveProfiles("local-demo")
@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class MvpBackendLiveSmokeTest {
    private static final String TOKEN = "local-mvp-live-smoke-service-token";
    private static final Path EXPORT_STORAGE =
            Path.of("target", "live-smoke-export-files").toAbsolutePath();

    @Container
    static final GenericContainer<?> ai =
            new GenericContainer<>("contextflow-ai-service:live-smoke")
                    .withEnv("CF_PROVIDER_MODE", "MOCK")
                    .withEnv("CF_INTERNAL_SERVICE_TOKEN", TOKEN)
                    .withExposedPorts(8000)
                    .withCommand(
                            "uvicorn",
                            "app.main:app",
                            "--host",
                            "0.0.0.0",
                            "--port",
                            "8000",
                            "--access-log",
                            "--no-use-colors")
                    .waitingFor(Wait.forHttp("/health"));

    @Container
    static final PostgreSQLContainer<?> db =
            new PostgreSQLContainer<>(
                    DockerImageName.parse("pgvector/pgvector:0.8.1-pg16")
                            .asCompatibleSubstituteFor("postgres"));

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry properties) {
        properties.add("CF_DB_URL", db::getJdbcUrl);
        properties.add("CF_DB_USERNAME", db::getUsername);
        properties.add("CF_DB_PASSWORD", db::getPassword);
        properties.add(
                "CF_CREDENTIAL_KEK_V1", () -> Base64.getEncoder().encodeToString(new byte[32]));
        properties.add("CF_INTERNAL_SERVICE_TOKEN", () -> TOKEN);
        properties.add(
                "contextflow.ai.base-url",
                () -> "http://" + ai.getHost() + ":" + ai.getMappedPort(8000));
        properties.add("contextflow.export.storage-directory", EXPORT_STORAGE::toString);
    }

    private final MockMvc mvc;
    private final ObjectMapper json;
    private final JdbcTemplate jdbc;
    private final EnvelopeCryptoService crypto;
    private final ChatBackgroundWorker chatWorker;
    private final EmbeddingOutboxWorker outboxWorker;
    private final DeletionCondensationRunner condensationRunner;

    @BeforeAll
    void installPlatformCredential() throws GeneralSecurityException {
        jdbc.update("DELETE FROM contextflow.ai_credentials WHERE owner_scope = 'PLATFORM'");
        UUID credentialId = UUID.randomUUID();
        var sealed = crypto.encrypt(null, credentialId, "AIzaSy-mock-platform-key");
        jdbc.update(
                """
                INSERT INTO contextflow.ai_credentials (
                    id, owner_scope, credential_version, status, masked_label,
                    encrypted_secret, wrapped_dek, kek_version, declared_tier, verified_at
                ) VALUES (?, 'PLATFORM', 1, 'ACTIVE', '****-mock', ?, ?, ?, 'PAID', now())
                """,
                credentialId,
                sealed.getEncryptedSecret(),
                sealed.getWrappedDek(),
                sealed.getKekVersion());
    }

    @Test
    void exercisesFullMvpFlowAgainstLiveAiService() throws Exception {
        // 1. Live BYOK Verify + Save (/internal/v1/ai/credentials/verify)
        mvc.perform(
                        post("/api/v1/me/credential/verify")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsString(
                                                Map.of("apiKey", "AIzaSy-live-smoke-user-key"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true));

        mvc.perform(
                        put("/api/v1/me/credential")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsString(
                                                Map.of(
                                                        "apiKey",
                                                        "AIzaSy-live-smoke-user-key",
                                                        "declaredTier",
                                                        "PAID",
                                                        "disclosureVersionAcknowledged",
                                                        "v1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // 2. Project + Conversation -> Context Box auto-populated
        UUID projectId =
                UUID.fromString(
                        postJson("/api/v1/projects", Map.of("name", "MVP Live Smoke"), 201)
                                .get("id")
                                .asText());
        JsonNode conv =
                postJson(
                        "/api/v1/projects/" + projectId + "/conversations",
                        Map.of("title", "Architecture"),
                        201);
        UUID convId = UUID.fromString(conv.get("id").asText());
        UUID stage1Id = UUID.fromString(conv.get("mainStageId").asText());

        // 3. Live Chat SSE Streaming (/internal/v1/ai/streams)
        String acceptedBody =
                mvc.perform(
                                post("/api/v1/ai/chat-requests")
                                        .header("Idempotency-Key", "live-smoke-chat-1")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                json.writeValueAsString(
                                                        Map.of(
                                                                "projectId",
                                                                projectId.toString(),
                                                                "conversationId",
                                                                convId.toString(),
                                                                "mainStageId",
                                                                stage1Id.toString(),
                                                                "userContentBlocks",
                                                                List.of(
                                                                        Map.of(
                                                                                "type",
                                                                                "TEXT",
                                                                                "text",
                                                                                "PostgreSQL pgvector decision summary"))))))
                        .andExpect(status().isAccepted())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);
        UUID requestId = UUID.fromString(json.readTree(acceptedBody).get("requestId").asText());

        assertThat(chatWorker.processSpecificAccepted(requestId)).isTrue();

        String statusBody =
                mvc.perform(get("/api/v1/ai/requests/{requestId}", requestId))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.status").value("COMPLETED"))
                        .andExpect(jsonPath("$.turnId").isNotEmpty())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);
        UUID turn1Id = UUID.fromString(json.readTree(statusBody).get("turnId").asText());

        MvcResult sseResult =
                mvc.perform(get("/api/v1/ai/requests/{requestId}/events", requestId)).andReturn();
        if (sseResult.getRequest().isAsyncStarted()) {
            sseResult = mvc.perform(asyncDispatch(sseResult)).andReturn();
        }
        assertThat(sseResult.getResponse().getStatus()).isEqualTo(200);
        String sseText = sseResult.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(sseText)
                .contains("event:request.accepted")
                .contains("event:assistant.started")
                .contains("event:assistant.delta")
                .contains("event:assistant.completed");

        // 4. Live Embeddings + Hybrid Search (/internal/v1/ai/embeddings)
        OutboxBatchOutcome batch = outboxWorker.processNextBatch();
        assertThat(batch.getCompletedCount()).isGreaterThan(0);

        mvc.perform(get("/api/v1/projects/{projectId}/search", projectId).param("q", "PostgreSQL"))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.items.length()").value(org.hamcrest.Matchers.greaterThan(0)));

        // 5. Chapter + Sub-Branch + Context Box + Export
        postJson(
                "/api/v1/projects/"
                        + projectId
                        + "/conversations/"
                        + convId
                        + "/stages/"
                        + stage1Id
                        + "/chapters",
                Map.of("title", "Storage", "startSequenceNo", 1, "endSequenceNo", 1),
                201);
        postJson(
                "/api/v1/projects/"
                        + projectId
                        + "/conversations/"
                        + convId
                        + "/stages/"
                        + stage1Id
                        + "/sub-branches",
                Map.of("title", "Alternatives", "anchorTurnId", turn1Id.toString()),
                201);

        mvc.perform(get("/api/v1/projects/{projectId}/context-box", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(3));

        String exportJson =
                mvc.perform(
                                post("/api/v1/exports")
                                        .header("Idempotency-Key", "live-smoke-export-1")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                json.writeValueAsString(
                                                        Map.of(
                                                                "exportScope",
                                                                "PROJECT_ARCHIVE",
                                                                "exportFormat",
                                                                "MARKDOWN",
                                                                "projectId",
                                                                projectId.toString()))))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);
        UUID exportId = UUID.fromString(json.readTree(exportJson).get("id").asText());
        String markdown =
                mvc.perform(get("/api/v1/exports/{exportId}/download", exportId))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);
        assertThat(markdown).contains("MVP Live Smoke").contains("Architecture");

        // 6. Live Deletion Condensation + Confirm + Execute (/internal/v1/ai/generate)
        UUID sessionId =
                UUID.fromString(
                        postJson(
                                        "/api/v1/projects/"
                                                + projectId
                                                + "/conversations/"
                                                + convId
                                                + "/stages/"
                                                + stage1Id
                                                + "/deletion-sessions",
                                        Map.of(),
                                        201)
                                .get("sessionId")
                                .asText());

        assertThat(condensationRunner.runNext()).isTrue();

        mvc.perform(
                        get(
                                "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}",
                                projectId,
                                sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stages[0].stageStatus").value("REVIEW_REQUIRED"))
                .andExpect(
                        jsonPath("$.stages[0].draftUnits[0].content")
                                .value(org.hamcrest.Matchers.startsWith("[MOCK]")));

        postJson(
                "/api/v1/projects/"
                        + projectId
                        + "/deletion-sessions/"
                        + sessionId
                        + "/stages/"
                        + stage1Id
                        + "/confirm-knowledge",
                Map.of(
                        "items",
                        List.of(Map.of("title", "Live Note", "content", "Condensed knowledge"))),
                200);
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/execute",
                                        projectId,
                                        sessionId)
                                .header("Idempotency-Key", "live-smoke-exec-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Context Box items for deleted Stage/Chapter/Sub-Branch are now UNAVAILABLE.
        mvc.perform(get("/api/v1/projects/{projectId}/context-box", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].linkStatus").value("UNAVAILABLE"));

        // 7. Verify all 4 real ai-service internal endpoints were called over HTTP
        String aiLogs = ai.getLogs();
        assertThat(aiLogs)
                .contains("POST /internal/v1/ai/credentials/verify HTTP/1.1\" 200")
                .contains("POST /internal/v1/ai/streams HTTP/1.1\" 200")
                .contains("POST /internal/v1/ai/embeddings HTTP/1.1\" 200")
                .contains("POST /internal/v1/ai/generate HTTP/1.1\" 200");
    }

    private JsonNode postJson(String url, Object body, int expectedStatus) throws Exception {
        String raw =
                mvc.perform(
                                post(url)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json.writeValueAsString(body)))
                        .andExpect(status().is(expectedStatus))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(raw);
    }
}
