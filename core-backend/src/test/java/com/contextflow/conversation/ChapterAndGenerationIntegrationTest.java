package com.contextflow.conversation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.ai.client.GenerateAiClient;
import com.contextflow.ai.repository.GenerationJob;
import com.contextflow.ai.service.GenerationTask;
import com.contextflow.ai.service.WorkspaceGenerationWorker;
import com.contextflow.credential.crypto.EnvelopeCryptoService;
import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.support.Pg16TestFixtures;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.security.GeneralSecurityException;
import java.util.Base64;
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
class ChapterAndGenerationIntegrationTest {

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
    private final WorkspaceGenerationWorker generationWorker;

    @MockitoBean private GenerateAiClient generateAiClient;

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
        var sealed = crypto.encrypt(null, platformCredId, "test-platform-key");
        jdbc.update(
                """
                INSERT INTO contextflow.ai_credentials (
                    id, owner_scope, credential_version, status, masked_label,
                    encrypted_secret, wrapped_dek, kek_version, declared_tier, verified_at
                ) VALUES (?, 'PLATFORM', 1, 'ACTIVE', '****-plat', ?, ?, ?, 'PAID', now())
                """,
                platformCredId,
                sealed.getEncryptedSecret(),
                sealed.getWrappedDek(),
                sealed.getKekVersion());
    }

    @Test
    void chapterLifecycleCreateRenameResizeSplitMergeAndStaleRevision() throws Exception {
        UUID projectId =
                Pg16TestFixtures.insertProject(
                        jdbc, LocalDemoIdentity.USER_ID, "Chapter Lifecycle", "ACTIVE");
        UUID conversationId = Pg16TestFixtures.insertConversation(jdbc, projectId, "Design");
        UUID stageId =
                Pg16TestFixtures.insertMainStage(jdbc, projectId, conversationId, 1, "Main 1");
        for (long seq = 1; seq <= 4; seq++) {
            Pg16TestFixtures.insertTurn(
                    jdbc,
                    LocalDemoIdentity.USER_ID,
                    projectId,
                    conversationId,
                    stageId,
                    null,
                    seq,
                    "Question " + seq,
                    "Answer " + seq);
        }

        String workspaceBase = "/api/v1/projects/" + projectId + "/conversations/" + conversationId;
        String chaptersBase = workspaceBase + "/stages/" + stageId + "/chapters";

        var created =
                mvc.perform(
                                post(chaptersBase)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                json.writeValueAsBytes(
                                                        Map.of(
                                                                "title",
                                                                "Initial",
                                                                "startSequenceNo",
                                                                1,
                                                                "endSequenceNo",
                                                                4))))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.title").value("Initial"))
                        .andReturn();
        JsonNode createdNode = json.readTree(created.getResponse().getContentAsByteArray());
        UUID chapterAId = UUID.fromString(createdNode.required("id").asText());
        long rev1 = createdNode.required("sourceRevision").asLong();

        var renamed =
                mvc.perform(
                                patch(chaptersBase + "/" + chapterAId)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                json.writeValueAsBytes(
                                                        Map.of(
                                                                "title",
                                                                "Architecture Setup",
                                                                "expectedRevision",
                                                                rev1))))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.title").value("Architecture Setup"))
                        .andReturn();
        long rev2 =
                json.readTree(renamed.getResponse().getContentAsByteArray())
                        .required("sourceRevision")
                        .asLong();
        assertThat(rev2).isGreaterThan(rev1);

        mvc.perform(
                        patch(chaptersBase + "/" + chapterAId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "title",
                                                        "Stale Update",
                                                        "expectedRevision",
                                                        rev1))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONFLICT_STALE_REVISION"));

        mvc.perform(
                        patch(chaptersBase + "/" + chapterAId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "splitAtSequenceNo",
                                                        3,
                                                        "splitTitle",
                                                        "Storage Layer",
                                                        "expectedRevision",
                                                        rev2))))
                .andExpect(status().isOk());

        var outlineAfterSplit =
                mvc.perform(get(workspaceBase + "/outline"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.chapters.length()").value(2))
                        .andReturn();
        JsonNode chaptersArr =
                json.readTree(outlineAfterSplit.getResponse().getContentAsByteArray())
                        .path("chapters");
        UUID chapterBId = UUID.fromString(chaptersArr.get(1).required("id").asText());

        var chapterARow =
                jdbc.queryForMap(
                        "SELECT start_sequence_no, end_sequence_no, source_revision FROM contextflow.chapters WHERE id = ?",
                        chapterAId);
        var chapterBRow =
                jdbc.queryForMap(
                        "SELECT start_sequence_no, end_sequence_no FROM contextflow.chapters WHERE id = ?",
                        chapterBId);
        assertThat(((Number) chapterARow.get("start_sequence_no")).longValue()).isEqualTo(1L);
        assertThat(((Number) chapterARow.get("end_sequence_no")).longValue()).isEqualTo(2L);
        assertThat(((Number) chapterBRow.get("start_sequence_no")).longValue()).isEqualTo(3L);
        assertThat(((Number) chapterBRow.get("end_sequence_no")).longValue()).isEqualTo(4L);
        long revA = ((Number) chapterARow.get("source_revision")).longValue();

        mvc.perform(
                        patch(chaptersBase + "/" + chapterAId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "mergeWithChapterId",
                                                        chapterBId,
                                                        "expectedRevision",
                                                        revA))))
                .andExpect(status().isOk());

        mvc.perform(get(workspaceBase + "/outline"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chapters.length()").value(1));
        var mergedRow =
                jdbc.queryForMap(
                        "SELECT start_sequence_no, end_sequence_no FROM contextflow.chapters WHERE id = ?",
                        chapterAId);
        assertThat(((Number) mergedRow.get("start_sequence_no")).longValue()).isEqualTo(1L);
        assertThat(((Number) mergedRow.get("end_sequence_no")).longValue()).isEqualTo(4L);
    }

    @Test
    void detectTopicsAndGenerateAndApproveChapterSummaryUpdatesContextBox() throws Exception {
        UUID projectId =
                Pg16TestFixtures.insertProject(
                        jdbc, LocalDemoIdentity.USER_ID, "Chapter Gen", "ACTIVE");
        UUID conversationId = Pg16TestFixtures.insertConversation(jdbc, projectId, "Decisions");
        UUID stageId =
                Pg16TestFixtures.insertMainStage(jdbc, projectId, conversationId, 1, "Main 1");
        Pg16TestFixtures.insertTurn(
                jdbc,
                LocalDemoIdentity.USER_ID,
                projectId,
                conversationId,
                stageId,
                null,
                1L,
                "Choose database",
                "PostgreSQL 16");
        Pg16TestFixtures.insertTurn(
                jdbc,
                LocalDemoIdentity.USER_ID,
                projectId,
                conversationId,
                stageId,
                null,
                2L,
                "Choose vector extension",
                "pgvector");

        when(generateAiClient.generate(
                        any(GenerationJob.class), any(UUID.class), anyString(), anyList()))
                .thenAnswer(inv -> {
                    GenerationJob job = inv.getArgument(0);
                    UUID callId = inv.getArgument(1);
                    ObjectNode root = json.createObjectNode();
                    root.put("dispatched", true);
                    root.put("correlation_id", job.getCorrelationId().toString());
                    root.put("provider_call_id", callId.toString());
                    root.putArray("native_output_steps");
                    root.putObject("usage")
                            .put("input_tokens", 60)
                            .put("output_tokens", 25)
                            .put("total_tokens", 85);

                    ObjectNode parsed = root.putObject("parsed_json");
                    if (job.getTask() == GenerationTask.CHAPTER_TOPIC_DETECTION) {
                        parsed.putArray("chapters")
                                .addObject()
                                .put("title", "Core Decisions")
                                .put("first", 1)
                                .put("last", 2);
                    } else {
                        parsed.put("summary", "Draft summary of core decisions.");
                    }
                    return root;
                });

        String workspaceBase = "/api/v1/projects/" + projectId + "/conversations/" + conversationId;
        String chaptersBase = workspaceBase + "/stages/" + stageId + "/chapters";

        var detectAccepted =
                mvc.perform(
                                post(chaptersBase + "/detect-topics")
                                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                        .andExpect(status().isAccepted())
                        .andReturn();
        String detectJobId =
                json.readTree(detectAccepted.getResponse().getContentAsByteArray())
                        .required("jobId")
                        .asText();

        assertThat(generationWorker.runNext()).isTrue();

        mvc.perform(get(workspaceBase + "/jobs/" + detectJobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.taskType").value("CHAPTER_TOPIC_DETECTION"))
                .andExpect(jsonPath("$.suggestions[0].title").value("Core Decisions"))
                .andExpect(jsonPath("$.suggestions[0].startSequenceNo").value(1))
                .andExpect(jsonPath("$.suggestions[0].endSequenceNo").value(2));

        var createdChapter =
                mvc.perform(
                                post(chaptersBase)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                json.writeValueAsBytes(
                                                        Map.of(
                                                                "title",
                                                                "Core Decisions",
                                                                "startSequenceNo",
                                                                1,
                                                                "endSequenceNo",
                                                                2))))
                        .andExpect(status().isCreated())
                        .andReturn();
        UUID chapterId =
                UUID.fromString(
                        json.readTree(createdChapter.getResponse().getContentAsByteArray())
                                .required("id")
                                .asText());

        var summaryAccepted =
                mvc.perform(
                                post(chaptersBase + "/" + chapterId + "/summaries/generate")
                                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                        .andExpect(status().isAccepted())
                        .andReturn();
        String summaryJobId =
                json.readTree(summaryAccepted.getResponse().getContentAsByteArray())
                        .required("jobId")
                        .asText();

        assertThat(generationWorker.runNext()).isTrue();

        var summaryJob =
                mvc.perform(get(workspaceBase + "/jobs/" + summaryJobId))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.status").value("COMPLETED"))
                        .andExpect(jsonPath("$.draft").value("Draft summary of core decisions."))
                        .andReturn();
        UUID summaryId =
                UUID.fromString(
                        json.readTree(summaryJob.getResponse().getContentAsByteArray())
                                .required("summaryId")
                                .asText());

        mvc.perform(
                        put(chaptersBase + "/" + chapterId + "/summaries/" + summaryId + "/approve")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "text",
                                                        "Approved executive summary of core decisions."))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approvalStatus").value("USER_EDITED"))
                .andExpect(
                        jsonPath("$.text").value("Approved executive summary of core decisions."));

        String dbStatus =
                jdbc.queryForObject(
                        "SELECT approval_status FROM contextflow.chapter_summaries WHERE id = ?",
                        String.class,
                        summaryId);
        assertThat(dbStatus).isEqualTo("USER_EDITED");

        mvc.perform(get("/api/v1/projects/" + projectId + "/context-box"))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath(
                                        "$.items[?(@.targetId=='"
                                                + chapterId
                                                + "' && @.targetKind=='CHAPTER')]")
                                .isNotEmpty())
                .andExpect(
                        jsonPath(
                                        "$.items[?(@.targetId=='"
                                                + chapterId
                                                + "' && @.targetKind=='CHAPTER')].summarySnippet")
                                .value(
                                        org.hamcrest.Matchers.hasItem(
                                                org.hamcrest.Matchers.containsString(
                                                        "Approved executive summary of core decisions."))));
    }
}
