package com.contextflow.knowledge;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.context.dto.KnowledgeRetrievalRequest;
import com.contextflow.context.dto.KnowledgeRetrievalResult;
import com.contextflow.context.port.KnowledgeRetrievalPort;
import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.knowledge.dto.EmbeddingBatchResponse;
import com.contextflow.knowledge.dto.EmbeddingUsageDto;
import com.contextflow.knowledge.dto.KnowledgeIngestionResult;
import com.contextflow.knowledge.dto.TurnContentBlockDto;
import com.contextflow.knowledge.dto.TurnIngestionRequest;
import com.contextflow.knowledge.port.EmbeddingClient;
import com.contextflow.knowledge.service.KnowledgeIngestionService;
import com.contextflow.knowledge.worker.EmbeddingOutboxWorker;
import com.contextflow.support.Pg16TestFixtures;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Collections;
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
            "contextflow.knowledge.outbox.platform-embedding-credential=mock-provider-credential",
            "contextflow.ai.worker.scheduling-enabled=false"
        })
@AutoConfigureMockMvc
@ActiveProfiles("local-demo")
@Testcontainers
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class KnowledgeItemManagementIntegrationTest {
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

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final KnowledgeIngestionService ingestionService;
    private final EmbeddingOutboxWorker outboxWorker;
    private final KnowledgeRetrievalPort retrievalPort;

    @MockitoBean private EmbeddingClient embeddingClient;

    private UUID projectId;
    private UUID conversationId;
    private UUID mainStageId;
    private UUID mainTurnId;

    @BeforeEach
    void setup() {
        jdbc.update("DELETE FROM contextflow.operation_receipts");
        jdbc.update("DELETE FROM contextflow.sot_decision_evidences");
        jdbc.update("DELETE FROM contextflow.sot_decisions");
        jdbc.update("DELETE FROM contextflow.embedding_outbox");
        jdbc.update("DELETE FROM contextflow.knowledge_chunks");
        jdbc.update("DELETE FROM contextflow.knowledge_items");
        jdbc.update("DELETE FROM contextflow.tombstones");
        jdbc.update("DELETE FROM contextflow.projects");

        Pg16TestFixtures.ensureUser(jdbc, DEMO_USER, "demo@contextflow.local", "Demo User");
        projectId = Pg16TestFixtures.insertProject(jdbc, DEMO_USER, "KB Mgmt Project", "ACTIVE");
        Pg16TestFixtures.insertIndexGeneration(jdbc, projectId, "ACTIVE");
        conversationId = Pg16TestFixtures.insertConversation(jdbc, projectId, "Conv 1");
        mainStageId =
                Pg16TestFixtures.insertMainStage(jdbc, projectId, conversationId, 1, "Stage 1");
        mainTurnId =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        DEMO_USER,
                        projectId,
                        conversationId,
                        mainStageId,
                        null,
                        1L,
                        "How should we configure HNSW?",
                        "Use hnsw.iterative_scan = relaxed_order on PostgreSQL 16.");

        when(embeddingClient.embedBatch(any(), anyString()))
                .thenReturn(
                        EmbeddingBatchResponse.builder()
                                .dispatched(true)
                                .occurredAt(Instant.now())
                                .completedAt(Instant.now())
                                .vectors(List.of(Collections.nCopies(1536, 0.02)))
                                .usageStatus("AVAILABLE")
                                .usage(new EmbeddingUsageDto(10L, 0L, 10L, 0L, 0L))
                                .build());
    }

    @Test
    void listAndGetKnowledgeItemsWithFiltersAndTombstoneStatus() throws Exception {
        KnowledgeIngestionResult ingested =
                ingestionService.ingestCommittedMainTurn(
                        TurnIngestionRequest.builder()
                                .projectId(projectId)
                                .conversationId(conversationId)
                                .mainStageId(mainStageId)
                                .turnId(mainTurnId)
                                .title("HNSW Config")
                                .userContentBlocks(
                                        List.of(
                                                TurnContentBlockDto.textBlock(
                                                        "How should we configure HNSW?")))
                                .assistantText("Use relaxed_order for filtered pgvector scans.")
                                .build());
        UUID activeMainItemId = ingested.getKnowledgeItemId();
        assertNotNull(activeMainItemId);

        UUID deletedOriginTurnId = UUID.randomUUID();
        UUID tombstoneId =
                Pg16TestFixtures.insertTombstone(
                        jdbc, projectId, "MAIN_STAGE", deletedOriginTurnId, "Deleted Stage 0");
        UUID noteId =
                Pg16TestFixtures.insertKnowledgeItem(
                        jdbc,
                        projectId,
                        "CONDENSED_CONTEXT_NOTE",
                        "Condensed Caching Note",
                        "Kiến trúc bộ nhớ đệm Redis cho phiên chat.",
                        true);
        jdbc.update(
                "UPDATE contextflow.knowledge_items SET source_tombstone_id = ? WHERE id = ?",
                tombstoneId,
                noteId);

        // Soft-deleted item must NEVER appear in GET /knowledge-items
        Pg16TestFixtures.insertKnowledgeItem(
                jdbc, projectId, "MAIN_TURN", "Deleted Item", "Should stay hidden", false);

        mvc.perform(get("/api/v1/projects/{projectId}/knowledge-items", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)));

        // Filter by itemType
        mvc.perform(
                        get("/api/v1/projects/{projectId}/knowledge-items", projectId)
                                .param("itemType", "CONDENSED_CONTEXT_NOTE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value(noteId.toString()))
                .andExpect(jsonPath("$.items[0].sourceLinkStatus").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.items[0].sourceTombstoneId").value(tombstoneId.toString()))
                .andExpect(jsonPath("$.items[0].sourceTombstoneLabel").value("Deleted Stage 0"));

        // Filter by query (Vietnamese keyword)
        mvc.perform(
                        get("/api/v1/projects/{projectId}/knowledge-items", projectId)
                                .param("query", "bộ nhớ đệm"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value(noteId.toString()));

        // Invalid itemType -> 400
        mvc.perform(
                        get("/api/v1/projects/{projectId}/knowledge-items", projectId)
                                .param("itemType", "BOGUS"))
                .andExpect(status().isBadRequest());

        // Detail before embedding -> PENDING
        mvc.perform(
                        get(
                                "/api/v1/projects/{projectId}/knowledge-items/{itemId}",
                                projectId,
                                activeMainItemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(activeMainItemId.toString()))
                .andExpect(jsonPath("$.sourceLinkStatus").value("AVAILABLE"))
                .andExpect(jsonPath("$.embeddingSummary.embeddingStatus").value("PENDING"))
                .andExpect(jsonPath("$.embeddingSummary.pendingChunks").value(1));

        // Process embedding -> INDEXED
        outboxWorker.processNextBatch();
        mvc.perform(
                        get(
                                "/api/v1/projects/{projectId}/knowledge-items/{itemId}",
                                projectId,
                                activeMainItemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.embeddingSummary.embeddingStatus").value("INDEXED"))
                .andExpect(jsonPath("$.embeddingSummary.embeddedChunks").value(1));

        // Foreign project -> 404; DELETING project -> 409 PROJECT_DELETING
        UUID otherUser = UUID.randomUUID();
        Pg16TestFixtures.ensureUser(jdbc, otherUser, "other-kb@contextflow.local", "Other");
        UUID foreignProject =
                Pg16TestFixtures.insertProject(jdbc, otherUser, "Foreign KB", "ACTIVE");
        mvc.perform(get("/api/v1/projects/{projectId}/knowledge-items", foreignProject))
                .andExpect(status().isNotFound());

        UUID deletingProject =
                Pg16TestFixtures.insertProject(jdbc, DEMO_USER, "Deleting KB", "DELETING");
        mvc.perform(get("/api/v1/projects/{projectId}/knowledge-items", deletingProject))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("PROJECT_DELETING"));
    }

    @Test
    void deleteKnowledgeItemSoftDeletesCancelsOutboxExcludesFromRagAndPreservesSot()
            throws Exception {
        KnowledgeIngestionResult ingested =
                ingestionService.ingestCommittedMainTurn(
                        TurnIngestionRequest.builder()
                                .projectId(projectId)
                                .conversationId(conversationId)
                                .mainStageId(mainStageId)
                                .turnId(mainTurnId)
                                .title("Delete Probe")
                                .userContentBlocks(
                                        List.of(
                                                TurnContentBlockDto.textBlock(
                                                        "Explain CF-KB-DEL-777")))
                                .assistantText("CF-KB-DEL-777 is handled by relaxed_order.")
                                .build());
        UUID itemId = ingested.getKnowledgeItemId();
        outboxWorker.processNextBatch();

        // Confirm RAG finds it BEFORE delete
        KnowledgeRetrievalResult beforeDelete =
                retrievalPort.retrieve(
                        KnowledgeRetrievalRequest.builder()
                                .projectId(projectId)
                                .conversationId(conversationId)
                                .mainStageId(mainStageId)
                                .queryText("CF-KB-DEL-777")
                                .build());
        assertEquals(1, beforeDelete.getItems().size());

        // Create an ACTIVE SoT decision referencing this KB_ITEM
        UUID sotId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.sot_decisions (
                    id, project_id, title, scope_description, decision_content, rationale,
                    status, confirmed_by_user_id
                ) VALUES (?, ?, 'KB Ref SoT', 'Retrieval', 'Keep relaxed_order', 'Latency', 'ACTIVE', ?)
                """,
                sotId,
                projectId,
                DEMO_USER);
        jdbc.update(
                """
                INSERT INTO contextflow.sot_decision_evidences (
                    id, project_id, decision_id, evidence_kind, evidence_source_id, evidence_status
                ) VALUES (?, ?, ?, 'KB_ITEM', ?, 'AVAILABLE')
                """,
                UUID.randomUUID(),
                projectId,
                sotId,
                itemId);

        // Second item still PENDING in outbox to verify DELETE cancels open outbox items
        UUID turn2Id =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        DEMO_USER,
                        projectId,
                        conversationId,
                        mainStageId,
                        null,
                        2L,
                        "Pending outbox item",
                        "Pending assistant text");
        UUID pendingItemId =
                ingestionService
                        .ingestCommittedMainTurn(
                                TurnIngestionRequest.builder()
                                        .projectId(projectId)
                                        .conversationId(conversationId)
                                        .mainStageId(mainStageId)
                                        .turnId(turn2Id)
                                        .title("Pending Item")
                                        .userContentBlocks(
                                                List.of(
                                                        TurnContentBlockDto.textBlock(
                                                                "Pending outbox item")))
                                        .assistantText("Pending assistant text")
                                        .build())
                        .getKnowledgeItemId();

        // Soft-delete both items
        mvc.perform(
                        delete(
                                "/api/v1/projects/{projectId}/knowledge-items/{itemId}",
                                projectId,
                                itemId))
                .andExpect(status().isNoContent());

        mvc.perform(
                        delete(
                                "/api/v1/projects/{projectId}/knowledge-items/{itemId}",
                                projectId,
                                pendingItemId))
                .andExpect(status().isNoContent());

        // Second DELETE -> 404
        mvc.perform(
                        delete(
                                "/api/v1/projects/{projectId}/knowledge-items/{itemId}",
                                projectId,
                                itemId))
                .andExpect(status().isNotFound());

        // GET detail -> 404; GET list -> empty
        mvc.perform(get("/api/v1/projects/{projectId}/knowledge-items/{itemId}", projectId, itemId))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/projects/{projectId}/knowledge-items", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));

        // DB state checks
        assertEquals(
                Boolean.FALSE,
                jdbc.queryForObject(
                        "SELECT is_active FROM contextflow.knowledge_items WHERE id = ?",
                        Boolean.class,
                        itemId));
        assertEquals(
                0,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.knowledge_chunks WHERE knowledge_item_id = ? AND is_active = true",
                        Integer.class,
                        itemId));
        assertEquals(
                "CANCELLED",
                jdbc.queryForObject(
                        "SELECT status FROM contextflow.embedding_outbox WHERE knowledge_item_id = ?",
                        String.class,
                        pendingItemId));

        // RAG immediately excludes soft-deleted item
        KnowledgeRetrievalResult afterDelete =
                retrievalPort.retrieve(
                        KnowledgeRetrievalRequest.builder()
                                .projectId(projectId)
                                .conversationId(conversationId)
                                .mainStageId(mainStageId)
                                .queryText("CF-KB-DEL-777")
                                .build());
        assertTrue(afterDelete.getItems().isEmpty());

        // SoT decision and original Turn remain intact
        assertEquals(
                "ACTIVE",
                jdbc.queryForObject(
                        "SELECT status FROM contextflow.sot_decisions WHERE id = ?",
                        String.class,
                        sotId));
        assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.turns WHERE id = ?",
                        Integer.class,
                        mainTurnId));
    }

    @Test
    void promoteQuoteFromUnmergedSubBranchWithDeletedSourceIsIdempotentAndIndexed()
            throws Exception {
        UUID branchId =
                Pg16TestFixtures.insertSubBranch(
                        jdbc,
                        projectId,
                        conversationId,
                        mainStageId,
                        mainTurnId,
                        "Exploration Branch");
        UUID deletedSourceSubTurnId = UUID.randomUUID();
        UUID tombstoneId =
                Pg16TestFixtures.insertTombstone(
                        jdbc, projectId, "SUB_BRANCH", branchId, "Deleted Sub-Branch Exploration");
        String snapshotText = "Verbatim sub-branch insight about pgvector HNSW tuning";
        UUID quoteRefId =
                Pg16TestFixtures.insertTurnQuoteReference(
                        jdbc,
                        projectId,
                        conversationId,
                        mainTurnId,
                        "SUB_BRANCH_TURN",
                        deletedSourceSubTurnId,
                        snapshotText,
                        true,
                        "UNAVAILABLE",
                        tombstoneId);

        // userConfirmed=false -> 400
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/quotes/{quoteRefId}/promote",
                                        projectId,
                                        quoteRefId)
                                .header("Idempotency-Key", "promote-unconf-" + UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"userConfirmed\":false}"))
                .andExpect(status().isBadRequest());

        // Foreign quoteRefId -> 404
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/quotes/{quoteRefId}/promote",
                                        projectId,
                                        UUID.randomUUID())
                                .header("Idempotency-Key", "promote-missing-" + UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"userConfirmed\":true}"))
                .andExpect(status().isNotFound());

        // ARCHIVED project -> 400
        UUID archivedProject =
                Pg16TestFixtures.insertProject(jdbc, DEMO_USER, "Archived KB", "ARCHIVED");
        Pg16TestFixtures.insertIndexGeneration(jdbc, archivedProject, "ACTIVE");
        UUID archivedConv = Pg16TestFixtures.insertConversation(jdbc, archivedProject, "AC");
        UUID archivedStage =
                Pg16TestFixtures.insertMainStage(jdbc, archivedProject, archivedConv, 1, "AS");
        UUID archivedTurn =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        DEMO_USER,
                        archivedProject,
                        archivedConv,
                        archivedStage,
                        null,
                        1L,
                        "Q",
                        "A");
        UUID archivedQuoteRef =
                Pg16TestFixtures.insertTurnQuoteReference(
                        jdbc,
                        archivedProject,
                        archivedConv,
                        archivedTurn,
                        "MAIN_TURN",
                        archivedTurn,
                        "Archived quote",
                        false,
                        "AVAILABLE",
                        null);
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/quotes/{quoteRefId}/promote",
                                        archivedProject,
                                        archivedQuoteRef)
                                .header("Idempotency-Key", "promote-arch-" + UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"userConfirmed\":true}"))
                .andExpect(status().isBadRequest());

        // DELETING project -> 409 PROJECT_DELETING
        UUID deletingProject =
                Pg16TestFixtures.insertProject(jdbc, DEMO_USER, "Deleting Promote", "DELETING");
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/quotes/{quoteRefId}/promote",
                                        deletingProject,
                                        quoteRefId)
                                .header("Idempotency-Key", "promote-del-" + UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"userConfirmed\":true}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("PROJECT_DELETING"));

        // Promote quote verbatim -> 201 Created
        String promoteKey = "promote-ok-" + UUID.randomUUID();
        Map<String, Object> promoteBody =
                Map.of("userConfirmed", true, "title", "HNSW Tuning Quote");
        MvcResult promotedRes =
                mvc.perform(
                                post(
                                                "/api/v1/projects/{projectId}/quotes/{quoteRefId}/promote",
                                                projectId,
                                                quoteRefId)
                                        .header("Idempotency-Key", promoteKey)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json.writeValueAsString(promoteBody)))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.itemType").value("PROMOTED_QUOTE"))
                        .andExpect(jsonPath("$.content").value(snapshotText))
                        .andExpect(
                                jsonPath("$.promotedFromQuoteRefId").value(quoteRefId.toString()))
                        .andExpect(jsonPath("$.sourceLinkStatus").value("UNAVAILABLE"))
                        .andExpect(jsonPath("$.sourceTombstoneId").value(tombstoneId.toString()))
                        .andExpect(
                                jsonPath("$.sourceTombstoneLabel")
                                        .value("Deleted Sub-Branch Exploration"))
                        .andExpect(jsonPath("$.embeddingSummary.embeddingStatus").value("PENDING"))
                        .andExpect(jsonPath("$.embeddingSummary.totalChunks").value(1))
                        .andReturn();
        JsonNode promotedNode = json.readTree(promotedRes.getResponse().getContentAsString());
        UUID promotedId = UUID.fromString(promotedNode.get("id").asText());

        // Same Idempotency-Key + same payload -> 201 with same id
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/quotes/{quoteRefId}/promote",
                                        projectId,
                                        quoteRefId)
                                .header("Idempotency-Key", promoteKey)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(promoteBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(promotedId.toString()));

        // Same Idempotency-Key + different title -> 409 IDEMPOTENCY_KEY_REUSED
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/quotes/{quoteRefId}/promote",
                                        projectId,
                                        quoteRefId)
                                .header("Idempotency-Key", promoteKey)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"userConfirmed\":true,\"title\":\"Changed Title\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("IDEMPOTENCY_KEY_REUSED"));

        // Different Idempotency-Key for same active quoteRefId -> idempotent return of existing id
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/quotes/{quoteRefId}/promote",
                                        projectId,
                                        quoteRefId)
                                .header("Idempotency-Key", "promote-ok-2-" + UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(promoteBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(promotedId.toString()));

        assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.knowledge_chunks WHERE knowledge_item_id = ?",
                        Integer.class,
                        promotedId));
        // Sub-branch remains unmerged and SoT untouched
        assertEquals(
                "ACTIVE",
                jdbc.queryForObject(
                        "SELECT status FROM contextflow.sub_branches WHERE id = ?",
                        String.class,
                        branchId));
        assertEquals(
                0,
                jdbc.queryForObject(
                        "SELECT count(*) FROM contextflow.sot_decisions WHERE project_id = ?",
                        Integer.class,
                        projectId));

        // Process outbox -> INDEXED, and Hybrid RAG retrieves it with linkStatus = UNAVAILABLE
        outboxWorker.processNextBatch();
        mvc.perform(
                        get(
                                "/api/v1/projects/{projectId}/knowledge-items/{itemId}",
                                projectId,
                                promotedId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.embeddingSummary.embeddingStatus").value("INDEXED"));

        KnowledgeRetrievalResult rag =
                retrievalPort.retrieve(
                        KnowledgeRetrievalRequest.builder()
                                .projectId(projectId)
                                .conversationId(conversationId)
                                .mainStageId(mainStageId)
                                .queryText("pgvector HNSW tuning")
                                .build());
        assertEquals(1, rag.getItems().size());
        assertEquals(promotedId, rag.getItems().getFirst().getKnowledgeItemId());
        assertEquals("UNAVAILABLE", rag.getItems().getFirst().getLinkStatus());

        // Soft-delete then re-promote with a new key -> creates a NEW active PROMOTED_QUOTE
        mvc.perform(
                        delete(
                                "/api/v1/projects/{projectId}/knowledge-items/{itemId}",
                                projectId,
                                promotedId))
                .andExpect(status().isNoContent());

        MvcResult repromoted =
                mvc.perform(
                                post(
                                                "/api/v1/projects/{projectId}/quotes/{quoteRefId}/promote",
                                                projectId,
                                                quoteRefId)
                                        .header(
                                                "Idempotency-Key",
                                                "promote-re-" + UUID.randomUUID())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"userConfirmed\":true}"))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.itemType").value("PROMOTED_QUOTE"))
                        .andReturn();
        UUID repromotedId =
                UUID.fromString(
                        json.readTree(repromoted.getResponse().getContentAsString())
                                .get("id")
                                .asText());
        assertTrue(!promotedId.equals(repromotedId));
    }
}
