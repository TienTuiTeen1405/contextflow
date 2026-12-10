package com.contextflow.conversation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.ai.client.AiStreamClient;
import com.contextflow.ai.client.AiStreamClient.AiStreamListener;
import com.contextflow.ai.client.GenerateAiClient;
import com.contextflow.ai.client.InternalStreamInput;
import com.contextflow.ai.client.InternalStreamOutcome;
import com.contextflow.ai.client.InternalStreamPayloads.InternalUsagePayload;
import com.contextflow.ai.client.InternalStreamPayloads.ProviderDispatchedPayload;
import com.contextflow.ai.repository.GenerationJob;
import com.contextflow.ai.service.ChatBackgroundWorker;
import com.contextflow.ai.service.WorkspaceGenerationWorker;
import com.contextflow.credential.crypto.EnvelopeCryptoService;
import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.knowledge.port.EmbeddingClient;
import com.contextflow.support.Pg16TestFixtures;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.security.GeneralSecurityException;
import java.time.Instant;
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
class SubBranchChatAndCondenseIntegrationTest {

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
    private final WorkspaceGenerationWorker generationWorker;

    @MockitoBean private AiStreamClient aiStreamClient;
    @MockitoBean private GenerateAiClient generateAiClient;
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

        UUID platformCredId = UUID.randomUUID();
        var platformSealed = crypto.encrypt(null, platformCredId, "test-platform-key");
        jdbc.update(
                """
                INSERT INTO contextflow.ai_credentials (
                    id, owner_scope, credential_version, status, masked_label,
                    encrypted_secret, wrapped_dek, kek_version, declared_tier, verified_at
                ) VALUES (?, 'PLATFORM', 1, 'ACTIVE', '****-plat', ?, ?, ?, 'PAID', now())
                """,
                platformCredId,
                platformSealed.getEncryptedSecret(),
                platformSealed.getWrappedDek(),
                platformSealed.getKekVersion());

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
    void subBranchChatStreamsPersistsOnBranchAndSkipsAutoKb() throws Exception {
        UUID projectId =
                Pg16TestFixtures.insertProject(
                        jdbc, LocalDemoIdentity.USER_ID, "SubBranch Chat", "ACTIVE");
        Pg16TestFixtures.insertIndexGeneration(jdbc, projectId, "ACTIVE");
        UUID conversationId = Pg16TestFixtures.insertConversation(jdbc, projectId, "Architecture");
        UUID stageId =
                Pg16TestFixtures.insertMainStage(jdbc, projectId, conversationId, 1, "Stage 1");
        UUID anchorTurnId =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        LocalDemoIdentity.USER_ID,
                        projectId,
                        conversationId,
                        stageId,
                        null,
                        1L,
                        "Choose primary DB",
                        "PostgreSQL 16");

        String workspaceBase = "/api/v1/projects/" + projectId + "/conversations/" + conversationId;
        var branchRes =
                mvc.perform(
                                post(workspaceBase + "/stages/" + stageId + "/sub-branches")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                json.writeValueAsBytes(
                                                        Map.of(
                                                                "anchorTurnId",
                                                                anchorTurnId,
                                                                "title",
                                                                "Cache Spike"))))
                        .andExpect(status().isCreated())
                        .andReturn();
        UUID branchId =
                UUID.fromString(
                        json.readTree(branchRes.getResponse().getContentAsByteArray())
                                .required("id")
                                .asText());

        doAnswer(
                        inv -> {
                            InternalStreamInput input = inv.getArgument(1);
                            AiStreamListener listener = inv.getArgument(3);
                            String reply = "Exploring Redis cache tradeoff.";
                            listener.onDispatched(
                                    new ProviderDispatchedPayload(
                                            input.getCorrelationId(),
                                            input.getProviderCallId(),
                                            Instant.now(),
                                            "prov-sb-1"));
                            listener.onDelta(reply);
                            return InternalStreamOutcome.builder()
                                    .completed(true)
                                    .dispatched(true)
                                    .occurredAt(Instant.now())
                                    .completedAt(Instant.now())
                                    .providerRequestId("prov-sb-1")
                                    .assistantText(reply)
                                    .nativeOutputSteps(
                                            List.of(Map.of("role", "model", "text", reply)))
                                    .finishReason("STOP")
                                    .usageStatus("AVAILABLE")
                                    .usage(new InternalUsagePayload(120L, 45L, 165L, 0L, 0L))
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
                                                                stageId,
                                                                "subBranchId",
                                                                branchId,
                                                                "userContentBlocks",
                                                                List.of(
                                                                        Map.of(
                                                                                "type",
                                                                                "TEXT",
                                                                                "text",
                                                                                "Should we add Redis?"))))))
                        .andExpect(status().isAccepted())
                        .andReturn();
        UUID requestId =
                UUID.fromString(
                        json.readTree(chatAccepted.getResponse().getContentAsByteArray())
                                .required("requestId")
                                .asText());

        assertThat(chatWorker.processSpecificAccepted(requestId)).isTrue();

        var statusRes =
                mvc.perform(get("/api/v1/ai/requests/{requestId}", requestId))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.status").value("COMPLETED"))
                        .andExpect(jsonPath("$.turnId").isNotEmpty())
                        .andReturn();
        UUID subBranchTurnId =
                UUID.fromString(
                        json.readTree(statusRes.getResponse().getContentAsByteArray())
                                .required("turnId")
                                .asText());

        mvc.perform(get(workspaceBase + "/sub-branches/" + branchId + "/turns"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(subBranchTurnId.toString()))
                .andExpect(
                        jsonPath("$.items[0].assistantText")
                                .value("Exploring Redis cache tradeoff."));

        mvc.perform(get(workspaceBase + "/stages/" + stageId + "/turns"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(anchorTurnId.toString()));

        Integer kbCount =
                jdbc.queryForObject(
                        """
                        SELECT COUNT(*) FROM contextflow.knowledge_items
                        WHERE project_id = ? AND source_turn_id = ?
                        """,
                        Integer.class,
                        projectId,
                        subBranchTurnId);
        assertThat(kbCount).isZero();
    }

    @Test
    void subBranchCondenseAllAndCherryPickConfirmToKnowledgeBase() throws Exception {
        UUID projectId =
                Pg16TestFixtures.insertProject(
                        jdbc, LocalDemoIdentity.USER_ID, "Condense E2E", "ACTIVE");
        Pg16TestFixtures.insertIndexGeneration(jdbc, projectId, "ACTIVE");
        UUID conversationId = Pg16TestFixtures.insertConversation(jdbc, projectId, "Storage");
        UUID stageId =
                Pg16TestFixtures.insertMainStage(jdbc, projectId, conversationId, 1, "Stage 1");
        UUID anchorTurnId =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        LocalDemoIdentity.USER_ID,
                        projectId,
                        conversationId,
                        stageId,
                        null,
                        1L,
                        "Select DB",
                        "PostgreSQL");
        UUID branchId =
                Pg16TestFixtures.insertSubBranch(
                        jdbc, projectId, conversationId, stageId, anchorTurnId, "Cache Deep Dive");
        UUID turnA =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        LocalDemoIdentity.USER_ID,
                        projectId,
                        conversationId,
                        stageId,
                        branchId,
                        1L,
                        "Use Redis?",
                        "Yes for ephemeral rate limits.");
        Pg16TestFixtures.insertTurn(
                jdbc,
                LocalDemoIdentity.USER_ID,
                projectId,
                conversationId,
                stageId,
                branchId,
                2L,
                "Eviction policy?",
                "allkeys-lru.");

        when(generateAiClient.generate(
                        any(GenerationJob.class), any(UUID.class), anyString(), anyList()))
                .thenAnswer(inv -> {
                    GenerationJob job = inv.getArgument(0);
                    UUID callId = inv.getArgument(1);
                    ObjectNode root = json.createObjectNode();
                    root.put("dispatched", true);
                    root.put("correlation_id", job.getCorrelationId().toString());
                    root.put("provider_call_id", callId.toString());
                    root.putObject("parsed_json").put("summary", "Condensed Redis decision note.");
                    root.putArray("native_output_steps");
                    root.putObject("usage")
                            .put("input_tokens", 80)
                            .put("output_tokens", 30)
                            .put("total_tokens", 110);
                    return root;
                });

        String workspaceBase = "/api/v1/projects/" + projectId + "/conversations/" + conversationId;
        String cherryPickKey = UUID.randomUUID().toString();
        byte[] cherryPickPayload =
                json.writeValueAsBytes(Map.of("mode", "CHERRY_PICK", "turnIds", List.of(turnA)));

        var cpAccepted =
                mvc.perform(
                                post(workspaceBase + "/sub-branches/" + branchId + "/condense")
                                        .header("Idempotency-Key", cherryPickKey)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(cherryPickPayload))
                        .andExpect(status().isAccepted())
                        .andReturn();
        String cpJobId =
                json.readTree(cpAccepted.getResponse().getContentAsByteArray())
                        .required("jobId")
                        .asText();

        mvc.perform(
                        post(workspaceBase + "/sub-branches/" + branchId + "/condense")
                                .header("Idempotency-Key", cherryPickKey)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(cherryPickPayload))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.jobId").value(cpJobId));

        assertThat(generationWorker.runNext()).isTrue();

        mvc.perform(get(workspaceBase + "/sub-branches/" + branchId + "/condense/" + cpJobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVIEW_REQUIRED"))
                .andExpect(jsonPath("$.taskType").value("SUB_BRANCH_CHERRY_PICK_CONDENSE"))
                .andExpect(jsonPath("$.draft").value("Condensed Redis decision note."))
                .andExpect(jsonPath("$.turnIds.length()").value(1));

        mvc.perform(
                        post(workspaceBase
                                        + "/sub-branches/"
                                        + branchId
                                        + "/condense/"
                                        + cpJobId
                                        + "/confirm")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "content",
                                                        "Final confirmed Redis caching decision."))))
                .andExpect(status().isOk());

        UUID kbItemId =
                jdbc.queryForObject(
                        """
                        SELECT id FROM contextflow.knowledge_items
                        WHERE project_id = ?
                          AND source_branch_id = ?
                          AND item_type = 'CONDENSED_CONTEXT_NOTE'
                          AND is_active = true
                        """,
                        UUID.class,
                        projectId,
                        branchId);
        assertThat(kbItemId).isNotNull();

        Integer chunkCount =
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM contextflow.knowledge_chunks WHERE knowledge_item_id = ?",
                        Integer.class,
                        kbItemId);
        assertThat(chunkCount).isPositive();

        String outboxStatus =
                jdbc.queryForObject(
                        "SELECT status FROM contextflow.embedding_outbox WHERE knowledge_item_id = ?",
                        String.class,
                        kbItemId);
        assertThat(outboxStatus).isEqualTo("PENDING");

        var allAccepted =
                mvc.perform(
                                post(workspaceBase + "/sub-branches/" + branchId + "/condense")
                                        .header("Idempotency-Key", UUID.randomUUID().toString())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json.writeValueAsBytes(Map.of("mode", "ALL"))))
                        .andExpect(status().isAccepted())
                        .andReturn();
        String allJobId =
                json.readTree(allAccepted.getResponse().getContentAsByteArray())
                        .required("jobId")
                        .asText();

        assertThat(generationWorker.runNext()).isTrue();

        mvc.perform(get(workspaceBase + "/sub-branches/" + branchId + "/condense/" + allJobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVIEW_REQUIRED"))
                .andExpect(jsonPath("$.taskType").value("SUB_BRANCH_CONDENSE_ALL"))
                .andExpect(jsonPath("$.turnIds.length()").value(2));
    }
}
