package com.contextflow.ai.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.ai.service.WorkspaceGenerationWorker;
import com.contextflow.context.dto.KnowledgeRetrievalRequest;
import com.contextflow.context.dto.RetrievalStatus;
import com.contextflow.context.port.KnowledgeRetrievalPort;
import com.contextflow.credential.crypto.EnvelopeCryptoService;
import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.knowledge.dto.EmbeddingBatchRequest;
import com.contextflow.knowledge.dto.EmbeddingBatchResponse;
import com.contextflow.knowledge.port.EmbeddingClient;
import com.contextflow.knowledge.port.EmbeddingCredentialProvider;
import com.contextflow.knowledge.worker.EmbeddingOutboxWorker;
import com.contextflow.support.Pg16TestFixtures;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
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
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class ChapterTopicLiveSmokeTest {
    private static final String TOKEN = "local-chapter-smoke-service-token";

    @Container
    static final GenericContainer<?> ai =
            new GenericContainer<>("contextflow-ai-service:live-smoke")
                    .withEnv("CF_PROVIDER_MODE", "MOCK")
                    .withEnv("CF_INTERNAL_SERVICE_TOKEN", TOKEN)
                    .withExposedPorts(8000)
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
    }

    private final MockMvc mvc;
    private final ObjectMapper json;
    private final JdbcTemplate jdbc;
    private final WorkspaceGenerationWorker worker;
    private final EmbeddingOutboxWorker outboxWorker;
    private final KnowledgeRetrievalPort retrieval;
    @MockitoBean private EmbeddingClient embeddingClient;
    @MockitoBean private EmbeddingCredentialProvider embeddingCredentialProvider;
    private UUID stage;
    private UUID lastTurn;
    private String base;

    @BeforeAll
    static void installPlatformCredential(
            @Autowired JdbcTemplate jdbc, @Autowired EnvelopeCryptoService crypto)
            throws GeneralSecurityException {
        var credential = UUID.randomUUID();
        var sealed = crypto.encrypt(null, credential, "mock-platform-key");
        jdbc.update(
                """
                INSERT INTO contextflow.ai_credentials
                    (id, owner_scope, credential_version, status, masked_label, encrypted_secret,
                     wrapped_dek, kek_version, declared_tier, verified_at)
                VALUES (?, 'PLATFORM', 1, 'ACTIVE', '****-mock', ?, ?, ?, 'PAID', now())
                """,
                credential,
                sealed.getEncryptedSecret(),
                sealed.getWrappedDek(),
                sealed.getKekVersion());
    }

    @BeforeEach
    void createStageWithTwoTurns() {
        var user = LocalDemoIdentity.USER_ID;
        var project = Pg16TestFixtures.insertProject(jdbc, user, "Chapter smoke", "ACTIVE");
        var conversation = Pg16TestFixtures.insertConversation(jdbc, project, "Design review");
        stage = Pg16TestFixtures.insertMainStage(jdbc, project, conversation, 1, "Storage");
        Pg16TestFixtures.insertTurn(
                jdbc, user, project, conversation, stage, null, 4, "Choose a DB.", "PostgreSQL.");
        lastTurn =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        user,
                        project,
                        conversation,
                        stage,
                        null,
                        9,
                        "Which extension?",
                        "pgvector.");
        base = "/api/v1/projects/" + project + "/conversations/" + conversation;
    }

    private UUID runJob(String path) throws Exception {
        var accepted =
                mvc.perform(post(path).header("Idempotency-Key", UUID.randomUUID().toString()))
                        .andExpect(status().isAccepted())
                        .andReturn();
        var job =
                UUID.fromString(
                        json.readTree(accepted.getResponse().getContentAsByteArray())
                                .path("jobId")
                                .asText());
        assertThat(worker.runNext()).isTrue();
        return job;
    }

    @Test
    void detectsTopicsAndMapsSuggestedBoundariesToMainTurnSequenceNumbers() throws Exception {
        var job = runJob(base + "/stages/" + stage + "/chapters/detect-topics");
        mvc.perform(get(base + "/jobs/{job}", job))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskType").value("CHAPTER_TOPIC_DETECTION"))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.suggestions.length()").value(1))
                .andExpect(jsonPath("$.suggestions[0].title").value("Discussion"))
                .andExpect(jsonPath("$.suggestions[0].startSequenceNo").value(4))
                .andExpect(jsonPath("$.suggestions[0].endSequenceNo").value(9));
    }

    @Test
    void generatesAndPersistsDraftForSelectedChapter() throws Exception {
        String chapters = base + "/stages/" + stage + "/chapters";
        var created =
                mvc.perform(
                                post(chapters)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {"title":"Extensions","startSequenceNo":9,"endSequenceNo":9}
                                                """))
                        .andExpect(status().isCreated())
                        .andReturn();
        var chapter = json.readTree(created.getResponse().getContentAsByteArray());
        var chapterId = UUID.fromString(chapter.required("id").asText());
        var job = runJob(chapters + "/" + chapterId + "/summaries/generate");

        var completed =
                mvc.perform(get(base + "/jobs/{job}", job))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.status").value("COMPLETED"))
                        .andExpect(jsonPath("$.taskType").value("CHAPTER_SUMMARY_GENERATION"))
                        .andExpect(jsonPath("$.turnIds.length()").value(1))
                        .andExpect(jsonPath("$.turnIds[0]").value(lastTurn.toString()))
                        .andReturn();
        var result = json.readTree(completed.getResponse().getContentAsByteArray());
        var draft = result.required("draft").asText();
        assertThat(draft).startsWith("[MOCK]").contains("history=1,");
        var stored =
                jdbc.queryForMap(
                        """
                        SELECT approval_status, summary_text, source_revision_snapshot
                        FROM contextflow.chapter_summaries WHERE chapter_id = ? AND id = ?
                        """,
                        chapterId,
                        UUID.fromString(result.required("summaryId").asText()));
        assertThat(stored)
                .containsEntry("approval_status", "DRAFT")
                .containsEntry("summary_text", draft)
                .containsEntry(
                        "source_revision_snapshot", chapter.required("sourceRevision").asLong());
    }

    @Test
    void confirmedCondenseFlowsThroughEmbeddingOutboxIntoHybridRetrieval() throws Exception {
        var user = LocalDemoIdentity.USER_ID;
        var project = Pg16TestFixtures.insertProject(jdbc, user, "Condense smoke", "ACTIVE");
        var conversation = Pg16TestFixtures.insertConversation(jdbc, project, "Review");
        var sourceStage = Pg16TestFixtures.insertMainStage(jdbc, project, conversation, 1, "Main");
        var anchor =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        user,
                        project,
                        conversation,
                        sourceStage,
                        null,
                        1,
                        "We need a database",
                        "PostgreSQL was selected.");
        var workspaceBase = "/api/v1/projects/" + project + "/conversations/" + conversation;
        var branchResponse =
                mvc.perform(
                                post(workspaceBase + "/stages/" + sourceStage + "/sub-branches")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                json.writeValueAsBytes(
                                                        java.util.Map.of(
                                                                "anchorTurnId",
                                                                anchor,
                                                                "title",
                                                                "Database decision"))))
                        .andExpect(status().isCreated())
                        .andReturn();
        var branch =
                UUID.fromString(
                        json.readTree(branchResponse.getResponse().getContentAsByteArray())
                                .path("id")
                                .asText());
        var branchTurn =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        user,
                        project,
                        conversation,
                        sourceStage,
                        branch,
                        1,
                        "Which database?",
                        "PostgreSQL.");
        jdbc.update(
                "INSERT INTO contextflow.index_generations(id,project_id,embedding_model,output_dimensionality,status) VALUES (?,?,'mock',1536,'ACTIVE')",
                UUID.randomUUID(),
                project);

        var accepted =
                mvc.perform(
                                post(workspaceBase + "/sub-branches/" + branch + "/condense")
                                        .header("Idempotency-Key", UUID.randomUUID().toString())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                json.writeValueAsBytes(
                                                        java.util.Map.of(
                                                                "mode",
                                                                "CHERRY_PICK",
                                                                "turnIds",
                                                                List.of(branchTurn)))))
                        .andExpect(status().isAccepted())
                        .andReturn();
        var job =
                UUID.fromString(
                        json.readTree(accepted.getResponse().getContentAsByteArray())
                                .path("jobId")
                                .asText());
        assertThat(worker.runNext()).isTrue();
        mvc.perform(get(workspaceBase + "/sub-branches/" + branch + "/condense/" + job))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVIEW_REQUIRED"))
                .andExpect(jsonPath("$.taskType").value("SUB_BRANCH_CHERRY_PICK_CONDENSE"));

        when(embeddingCredentialProvider.resolvePlatformCredential(any()))
                .thenReturn(Optional.of("mock-platform-key"));
        when(embeddingClient.embedBatch(any(EmbeddingBatchRequest.class), anyString()))
                .thenReturn(
                        EmbeddingBatchResponse.builder()
                                .dispatched(true)
                                .vectors(List.of(Collections.nCopies(1536, 0.015625)))
                                .build());
        mvc.perform(
                        post(workspaceBase
                                        + "/sub-branches/"
                                        + branch
                                        + "/condense/"
                                        + job
                                        + "/confirm")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                java.util.Map.of(
                                                        "content",
                                                        "PostgreSQL was selected for relational storage."))))
                .andExpect(status().isOk());
        UUID item =
                jdbc.queryForObject(
                        "SELECT id FROM contextflow.knowledge_items WHERE project_id=? AND source_branch_id=? AND item_type='CONDENSED_CONTEXT_NOTE' AND is_active",
                        UUID.class,
                        project,
                        branch);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT status FROM contextflow.embedding_outbox WHERE knowledge_item_id=?",
                                String.class,
                                item))
                .isEqualTo("PENDING");
        assertThat(outboxWorker.processNextBatch().getCompletedCount()).isPositive();
        var result =
                retrieval.retrieve(
                        KnowledgeRetrievalRequest.builder()
                                .projectId(project)
                                .queryText("PostgreSQL relational storage decision")
                                .maxCandidates(10)
                                .build());
        assertThat(result.getRetrievalStatus()).isEqualTo(RetrievalStatus.COMPLETE);
        assertThat(result.getItems()).anyMatch(hit -> item.equals(hit.getKnowledgeItemId()));
    }
}
