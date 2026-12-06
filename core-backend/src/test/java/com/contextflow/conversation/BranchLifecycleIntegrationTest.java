package com.contextflow.conversation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.contextflow.ai.service.ContinuityEpochBootstrap;
import com.contextflow.context.repository.ContextSourceRepository;
import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.knowledge.dto.TurnIngestionRequest;
import com.contextflow.knowledge.service.KnowledgeIngestionService;
import com.contextflow.retrieval.repository.HybridRetrievalRepository;
import com.contextflow.support.Pg16TestFixtures;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(
        properties = {
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties",
            "contextflow.knowledge.outbox.scheduling-enabled=false",
            "contextflow.ai.worker.scheduling-enabled=false"
        })
@Testcontainers
@ActiveProfiles("local-demo")
@AutoConfigureMockMvc
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class BranchLifecycleIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> db =
            new PostgreSQLContainer<>(
                    DockerImageName.parse("pgvector/pgvector:0.8.1-pg16")
                            .asCompatibleSubstituteFor("postgres"));

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry p) {
        p.add("spring.datasource.url", db::getJdbcUrl);
        p.add("spring.datasource.username", db::getUsername);
        p.add("spring.datasource.password", db::getPassword);
        p.add("spring.flyway.url", db::getJdbcUrl);
        p.add("spring.flyway.user", db::getUsername);
        p.add("spring.flyway.password", db::getPassword);
    }

    private final JdbcTemplate jdbc;
    private final MockMvc mvc;
    private final ObjectMapper json;
    private final ContinuityEpochBootstrap epochs;
    private final HybridRetrievalRepository retrieval;
    private final KnowledgeIngestionService ingestion;
    private final ContextSourceRepository context;
    private UUID project, conversation, stage, epoch, generation;
    private String base, stages;

    @BeforeEach
    void setup() {
        jdbc.update("DELETE FROM contextflow.projects");
        project = UUID.randomUUID();
        conversation = UUID.randomUUID();
        stage = UUID.randomUUID();
        generation = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.projects(id,owner_user_id,name) VALUES (?,?,'Branch tests')",
                project,
                LocalDemoIdentity.USER_ID);
        jdbc.update(
                "INSERT INTO contextflow.conversations(id,project_id,title) VALUES (?,?,'Conversation')",
                conversation,
                project);
        jdbc.update(
                "INSERT INTO contextflow.main_stages(id,project_id,conversation_id,title,stage_order) VALUES (?,?,?,'Main',1)",
                stage,
                project,
                conversation);
        jdbc.update(
                "INSERT INTO contextflow.index_generations(id,project_id,embedding_model,output_dimensionality,status) VALUES (?,?,'mock',1536,'ACTIVE')",
                generation,
                project);
        epoch = epochs.initializeForMainStage(project, conversation, stage);
        base = "/api/v1/projects/" + project + "/conversations/" + conversation;
        stages = base + "/stages/" + stage;
    }

    @Test
    void rolloverAndMacroForkCreateIndependentSiblingRoutesWithoutSyntheticTurns()
            throws Exception {
        UUID next =
                id(postJson(stages + "/rollover", Map.of(), null).andExpect(status().isCreated()));
        assertThat(
                        jdbc.queryForObject(
                                "SELECT status FROM contextflow.main_stages WHERE id=?",
                                String.class,
                                stage))
                .isEqualTo("LOCKED_READONLY");
        UUID fork =
                id(
                        postJson(stages + "/macro-fork", Map.of("title", "Parallel"), null)
                                .andExpect(status().isCreated()));
        for (UUID child : List.of(next, fork)) {
            assertThat(
                            jdbc.queryForObject(
                                    "SELECT parent_stage_id=? AND ancestor_stage_ids=ARRAY[?::uuid] FROM contextflow.main_stages WHERE id=?",
                                    Boolean.class,
                                    stage,
                                    stage,
                                    child))
                    .isTrue();
            assertThat(activeEpoch(child)).isNotEqualTo(epoch);
        }
        assertThat(activeEpoch(next)).isNotEqualTo(activeEpoch(fork));
        assertThat(count("SELECT count(*) FROM contextflow.turns WHERE project_id=?", project))
                .isZero();
        postJson(stages + "/rollover", Map.of(), null).andExpect(status().isConflict());
    }

    @Test
    void rejectsNestedAnchorThenReadsBranchWithItsAnchor() throws Exception {
        UUID anchor = turn(null, 1, "anchor");
        UUID branch =
                id(
                        postJson(
                                        stages + "/sub-branches",
                                        Map.of("anchorTurnId", anchor, "title", "B"),
                                        null)
                                .andExpect(status().isCreated()));
        UUID child = turn(branch, 1, "child");
        postJson(stages + "/sub-branches", Map.of("anchorTurnId", child, "title", "nested"), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        mvc.perform(get(base + "/sub-branches/" + branch + "/turns"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anchor.id").value(anchor.toString()))
                .andExpect(jsonPath("$.items[0].id").value(child.toString()));
        assertThat(
                        count(
                                "SELECT count(*) FROM contextflow.sub_branches WHERE project_id=?",
                                project))
                .isOne();
    }

    @Test
    void branchTurnCursorPages() throws Exception {
        UUID anchor = turn(null, 1, "anchor");
        UUID branch =
                id(
                        postJson(
                                        stages + "/sub-branches",
                                        Map.of("anchorTurnId", anchor, "title", "Paged"),
                                        null)
                                .andExpect(status().isCreated()));
        for (int sequence = 1; sequence <= 5; sequence++) turn(branch, sequence, "turn " + sequence);

        mvc.perform(get(base + "/sub-branches/" + branch + "/turns").param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].sequenceNo").value(org.hamcrest.Matchers.contains(1, 2)))
                .andExpect(jsonPath("$.nextAfterSequence").value(2))
                .andExpect(jsonPath("$.hasMore").value(true));
        mvc.perform(
                        get(base + "/sub-branches/" + branch + "/turns")
                                .param("afterSequence", "2")
                                .param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].sequenceNo").value(org.hamcrest.Matchers.contains(3, 4)))
                .andExpect(jsonPath("$.nextAfterSequence").value(4))
                .andExpect(jsonPath("$.hasMore").value(true));
        mvc.perform(
                        get(base + "/sub-branches/" + branch + "/turns")
                                .param("afterSequence", "4")
                                .param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].sequenceNo").value(org.hamcrest.Matchers.contains(5)))
                .andExpect(jsonPath("$.nextAfterSequence").value(5))
                .andExpect(jsonPath("$.hasMore").value(false));

    }

    @Test
    void branchTurnsAreIsolatedAcrossProjects() throws Exception {
        UUID anchor = turn(null, 1, "anchor");
        UUID branch =
                id(
                        postJson(
                                        stages + "/sub-branches",
                                        Map.of("anchorTurnId", anchor, "title", "Project A"),
                                        null)
                                .andExpect(status().isCreated()));
UUID otherProject = Pg16TestFixtures.insertProject(jdbc, LocalDemoIdentity.USER_ID, "Other scope", "ACTIVE");
        UUID otherConversation = Pg16TestFixtures.insertConversation(jdbc, otherProject, "Other scope");
        UUID otherStage = Pg16TestFixtures.insertMainStage(jdbc, otherProject, otherConversation, 1, "Main");
        UUID otherAnchor = Pg16TestFixtures.insertTurn(jdbc, LocalDemoIdentity.USER_ID, otherProject,
                otherConversation, otherStage, null, 1, "anchor", "answer");
        UUID otherBranch = Pg16TestFixtures.insertSubBranch(jdbc, otherProject, otherConversation,
                otherStage, otherAnchor, "Foreign");
        mvc.perform(get("/api/v1/projects/" + otherProject + "/conversations/" + conversation
                        + "/sub-branches/" + branch + "/turns"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/projects/" + project + "/conversations/" + conversation
                        + "/sub-branches/" + otherBranch + "/turns"))
               @Test
    void branchTurnsAreIsolatedAcrossProjects() throws Exception {
        UUID anchor = turn(null, 1, "anchor");
        UUID branch =
                id(
                        postJson(
                                        stages + "/sub-branches",
                                        Map.of("anchorTurnId", anchor, "title", "Project A"),
                                        null)
                                .andExpect(status().isCreated()));
UUID otherProject = Pg16TestFixtures.insertProject(jdbc, LocalDemoIdentity.USER_ID, "Other scope", "ACTIVE");
        UUID otherConversation = Pg16TestFixtures.insertConversation(jdbc, otherProject, "Other scope");
        UUID otherStage = Pg16TestFixtures.insertMainStage(jdbc, otherProject, otherConversation, 1, "Main");
        UUID otherAnchor = Pg16TestFixtures.insertTurn(jdbc, LocalDemoIdentity.USER_ID, otherProject,
                otherConversation, otherStage, null, 1, "anchor", "answer");
        UUID otherBranch = Pg16TestFixtures.insertSubBranch(jdbc, otherProject, otherConversation,
                otherStage, otherAnchor, "Foreign");
        mvc.perform(get("/api/v1/projects/" + otherProject + "/conversations/" + conversation
                        + "/sub-branches/" + branch + "/turns"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/projects/" + project + "/conversations/" + conversation
                        + "/sub-branches/" + otherBranch + "/turns"))
                .andExpect(status().isNotFound());
    }

    @Test
    void rolloverAndArchiveRejectDeletingScopes() throws Exception {
        UUID anchor = turn(null, 1, "anchor");
        UUID branch =
                id(
                        postJson(
                                        stages + "/sub-branches",
                                        Map.of("anchorTurnId", anchor, "title", "Deleting"),
                                        null)
                                .andExpect(status().isCreated()));
        jdbc.update("UPDATE contextflow.sub_branches SET status='DELETING' WHERE id=?", branch);
        mvc.perform(patch(base + "/sub-branches/" + branch)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ARCHIVED\"}"))
                .andExpect(status().isNotFound());
        jdbc.update("UPDATE contextflow.sub_branches SET status='ACTIVE' WHERE id=?", branch);
        jdbc.update("UPDATE contextflow.main_stages SET status='DELETING' WHERE id=?", stage);
        postJson(stages + "/rollover", Map.of(), null).andExpect(status().isConflict());
        jdbc.update("UPDATE contextflow.main_stages SET status='ACTIVE' WHERE id=?", stage);
        jdbc.update("UPDATE contextflow.conversations SET status='DELETING' WHERE id=?", conversation);
        mvc.perform(patch(base)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ARCHIVED\"}"))
                .andExpect(status().isNotFound());
    }

     .andExpect(status().isNotFound());
    }

    @Test
    void rolloverAndArchiveRejectDeletingScopes() throws Exception {
        UUID anchor = turn(null, 1, "anchor");
        UUID branch =
                id(
                        postJson(
                                        stages + "/sub-branches",
                                        Map.of("anchorTurnId", anchor, "title", "Deleting"),
                                        null)
                                .andExpect(status().isCreated()));
        jdbc.update("UPDATE contextflow.sub_branches SET status='DELETING' WHERE id=?", branch);
        mvc.perform(patch(base + "/sub-branches/" + branch)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ARCHIVED\"}"))
                .andExpect(status().isNotFound());
        jdbc.update("UPDATE contextflow.sub_branches SET status='ACTIVE' WHERE id=?", branch);
        jdbc.update("UPDATE contextflow.main_stages SET status='DELETING' WHERE id=?", stage);
        postJson(stages + "/rollover", Map.of(), null).andExpect(status().isConflict());
        jdbc.update("UPDATE contextflow.main_stages SET status='ACTIVE' WHERE id=?", stage);
        jdbc.update("UPDATE contextflow.conversations SET status='DELETING' WHERE id=?", conversation);
        mvc.perform(patch(base)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ARCHIVED\"}"))
                .andExpect(status().isNotFound());
    }
    @Test
    void rollsBackAllSplitWritesWhenSecondMainEpochFails() throws Exception {
        UUID anchor = turn(null, 1, "start"), a = turn(null, 2, "quartz");
        index(a, "quartz");
        Map<String, Object> request = preview(anchor, List.of(a));
        jdbc.execute(
                "ALTER TABLE contextflow.continuity_epochs ADD CONSTRAINT simulate_epoch_failure CHECK (epoch_no<2)");
        try {
            // Depending on the exception resolver a database error may surface through MockMvc.
            try {
                var response =
                        postJson(stages + "/retroactive-branch", request, "split-rollback")
                                .andReturn()
                                .getResponse();
                assertThat(response.getStatus()).isGreaterThanOrEqualTo(400);
            } catch (jakarta.servlet.ServletException failure) {
                assertThat(failure).hasRootCauseInstanceOf(java.sql.SQLException.class);
            }
            assertThat(activeEpoch(stage)).isEqualTo(epoch);
            assertThat(
                            count(
                                    "SELECT count(*) FROM contextflow.continuity_epochs WHERE project_id=?",
                                    project))
                    .isOne();
            assertThat(
                            count(
                                    "SELECT count(*) FROM contextflow.sub_branches WHERE project_id=?",
                                    project))
                    .isZero();
            assertThat(
                            count(
                                    "SELECT count(*) FROM contextflow.turns WHERE id=? AND sub_branch_id IS NULL",
                                    a))
                    .isOne();
            assertThat(retrieval.searchKeyword(project, generation, "quartz", 10)).hasSize(1);
            assertThat(
                            count(
                                    "SELECT count(*) FROM contextflow.operation_receipts WHERE project_id=?",
                                    project))
                    .isZero();
        } finally {
            jdbc.execute(
                    "ALTER TABLE contextflow.continuity_epochs DROP CONSTRAINT simulate_epoch_failure");
        }
        postJson(stages + "/retroactive-branch", request, "split-rollback")
                .andExpect(status().isCreated());
    }

    @Test
    void splitRebuildsBothEpochsHidesRagImmediatelyAndRestoresOnlySelectedItems() throws Exception {
        UUID anchor = turn(null, 1, "seed"),
                a = turn(null, 2, "cobalt"),
                b = turn(null, 3, "quartz"),
                suffix = turn(null, 4, "remaining");
        index(a, "cobalt");
        index(b, "quartz");
        entry(epoch, 1, a);
        entry(epoch, 2, suffix);
        var request = preview(anchor, List.of(a, b));
        UUID branch =
                id(
                        postJson(stages + "/retroactive-branch", request, "split")
                                .andExpect(status().isCreated()));
        assertThat(
                        id(
                                postJson(stages + "/retroactive-branch", request, "split")
                                        .andExpect(status().isCreated())))
                .isEqualTo(branch);
        postJson(stages + "/retroactive-branch", request, "another")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONFLICT_STALE_REVISION"));
        assertThat(
                        jdbc.queryForObject(
                                "SELECT status FROM contextflow.continuity_epochs WHERE id=?",
                                String.class,
                                epoch))
                .isEqualTo("INVALIDATED");
        assertThat(activeEpoch(stage)).isNotIn(epoch, activeEpoch(branch));
        var main = context.findStageScope(project, conversation, stage, null).orElseThrow();
        var side = context.findStageScope(project, conversation, stage, branch).orElseThrow();
        assertThat(context.findNonActiveHistoryTurns(main, null, Set.of()))
                .extracting("turnId")
                .containsExactly(anchor, suffix);
        assertThat(context.findNonActiveHistoryTurns(side, branch, Set.of()))
                .extracting("turnId")
                .containsExactly(anchor, a, b);
        assertThat(context.findActiveWindowTurns(project, conversation, stage, branch, 8))
                .isEmpty();
        assertThat(context.findActiveWindowTurns(project, conversation, stage, null, 8)).isEmpty();
        assertThat(retrieval.searchKeyword(project, generation, "quartz", 10)).isEmpty();
        assertThat(retrieval.searchKeyword(project, generation, "cobalt", 10)).isEmpty();
        assertThat(ingestion.ingestIfStillOnMain(ingest(a, "late")).isSkipped()).isTrue();
        postJson(
                        base + "/sub-branches/" + branch + "/merge-selection",
                        Map.of("turnIds", List.of(b)),
                        null)
                .andExpect(status().isOk());
        assertThat(retrieval.searchKeyword(project, generation, "quartz", 10)).hasSize(1);
        assertThat(retrieval.searchKeyword(project, generation, "cobalt", 10)).isEmpty();
        assertThat(count("SELECT count(*) FROM contextflow.turns WHERE sub_branch_id=?", branch))
                .isEqualTo(2);
    }

    @Test
    void deletionPurgesTechnicalStateAndPreservesIndependentKnowledgeAndOutsideQuote()
            throws Exception {
        UUID anchor = turn(null, 1, "main"),
                branch =
                        id(
                                postJson(
                                                stages + "/sub-branches",
                                                Map.of("anchorTurnId", anchor, "title", "B"),
                                                null)
                                        .andExpect(status().isCreated()));
        UUID a = turn(branch, 1, "amber"), b = turn(branch, 2, "opal"), old = activeEpoch(branch);
        entry(old, 1, a);
        entry(old, 2, b);
        UUID quote = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.turn_quote_references(id,project_id,conversation_id,turn_id,source_kind,source_id,
                source_revision,locator,content_hash,snapshot_text,exclude_from_auto_kb) VALUES (?,?,?,?,'SUB_BRANCH_TURN',?,'1','{}',?,'amber',true)
                """,
                quote,
                project,
                conversation,
                anchor,
                a,
                new byte[32]);
        postJson(
                        base + "/sub-branches/" + branch + "/merge-selection",
                        Map.of("turnIds", List.of(a)),
                        null)
                .andExpect(status().isOk());
        UUID job = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.ai_jobs(id,project_id,correlation_id,job_type,target_scope_type,target_scope_id,status,result_payload)
                VALUES (?,?,?,'SUB_BRANCH_CHERRY_PICK_CONDENSE','SUB_BRANCH',?,'REVIEW_REQUIRED',jsonb_build_object('turnIds',jsonb_build_array(?::uuid)))
                """,
                job,
                project,
                UUID.randomUUID(),
                branch,
                a);
        jdbc.update(
                "INSERT INTO contextflow.ai_job_provider_steps(id,project_id,job_id,source_scope_type,source_scope_id,native_output_steps) VALUES (?,?,?,'SUB_BRANCH',?,'[]')",
                UUID.randomUUID(),
                project,
                job,
                branch);
        String branchUrl = base + "/sub-branches/" + branch;
        mvc.perform(delete(branchUrl + "/turns/" + a).header("Idempotency-Key", "deleteTurn"))
                .andExpect(status().isNoContent());
        assertThat(activeEpoch(branch)).isNotEqualTo(old);
        assertThat(
                        count(
                                "SELECT count(*) FROM contextflow.continuity_turn_entries WHERE turn_id=?",
                                a))
                .isZero();
        assertThat(
                        count(
                                "SELECT count(*) FROM contextflow.ai_job_provider_steps WHERE job_id=?",
                                job))
                .isZero();
        assertThat(
                        jdbc.queryForObject(
                                "SELECT link_status='UNAVAILABLE' AND snapshot_text='amber' AND tombstone_id IS NOT NULL FROM contextflow.turn_quote_references WHERE id=?",
                                Boolean.class,
                                quote))
                .isTrue();
        mvc.perform(delete(branchUrl).header("Idempotency-Key", "deleteBranch"))
                .andExpect(status().isNoContent());
        mvc.perform(delete(branchUrl).header("Idempotency-Key", "deleteBranch"))
                .andExpect(status().isNoContent());
        assertThat(
                        count(
                                "SELECT count(*) FROM contextflow.continuity_epochs WHERE sub_branch_id=?",
                                branch))
                .isZero();
        assertThat(count("SELECT count(*) FROM contextflow.tombstones WHERE project_id=?", project))
                .isEqualTo(3);
        assertThat(retrieval.searchKeyword(project, generation, "amber", 10)).hasSize(1);
    }

    private Map<String, Object> preview(UUID anchor, List<UUID> turns) throws Exception {
        Map<String, Object> request =
                new LinkedHashMap<>(
                        Map.of("anchorTurnId", anchor, "turnIds", turns, "title", "Off-topic"));
        var result =
                postJson(stages + "/retroactive-branch/preview", request, null)
                        .andExpect(status().isOk());
        request.put("fingerprint", response(result).get("fingerprint").asText());
        return request;
    }

    private void entry(UUID epochId, int ordinal, UUID turn) {
        jdbc.update(
                "INSERT INTO contextflow.continuity_turn_entries(project_id,conversation_id,epoch_id,ordinal,turn_id,native_output_steps) VALUES (?,?,?,?,?,'[{\"type\":\"text\",\"text\":\"native\"}]')",
                project,
                conversation,
                epochId,
                ordinal,
                turn);
    }

    private ResultActions postJson(String path, Object body, String key) throws Exception {
        var req =
                post(path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(body));
        if (key != null) req.header("Idempotency-Key", key);
        return mvc.perform(req);
    }

    private JsonNode response(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsByteArray());
    }

    private UUID id(ResultActions result) throws Exception {
        return UUID.fromString(response(result).get("id").asText());
    }

    private UUID activeEpoch(UUID route) {
        return jdbc.queryForObject(
                "SELECT id FROM contextflow.continuity_epochs WHERE route_id=? AND status='ACTIVE'",
                UUID.class,
                route);
    }

    private int count(String query, UUID id) {
        return jdbc.queryForObject(query, Integer.class, id);
    }

    private TurnIngestionRequest ingest(UUID id, String content) {
        return TurnIngestionRequest.builder()
                .projectId(project)
                .conversationId(conversation)
                .mainStageId(stage)
                .turnId(id)
                .title(content)
                .assistantText(content)
                .sourceRevision(1)
                .build();
    }

    private void index(UUID id, String content) {
        ingestion.ingestIfStillOnMain(ingest(id, content));
    }

    private UUID turn(UUID branch, int seq, String content) {
        UUID req = UUID.randomUUID(), id = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.ai_requests(id,user_id,project_id,conversation_id,main_stage_id,sub_branch_id,
                idempotency_key,payload_hash,correlation_id,status,finished_at) VALUES (?,?,?,?,?,?,?,?,?,'COMPLETED',now())
                """,
                req,
                LocalDemoIdentity.USER_ID,
                project,
                conversation,
                stage,
                branch,
                req.toString(),
                new byte[32],
                UUID.randomUUID());
        jdbc.update(
                """
                INSERT INTO contextflow.turns(id,project_id,conversation_id,main_stage_id,sub_branch_id,request_id,sequence_no,user_content_blocks,assistant_text)
                VALUES (?,?,?,?,?,?,?,'[{"type":"TEXT","text":"question"}]',?)
                """,
                id,
                project,
                conversation,
                stage,
                branch,
                req,
                seq,
                content);
        return id;
    }
}
