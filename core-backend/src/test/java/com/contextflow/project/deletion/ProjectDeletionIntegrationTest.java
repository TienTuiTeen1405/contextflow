package com.contextflow.project.deletion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.export.dto.ExportFormat;
import com.contextflow.export.storage.ExportFileStorage;
import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.project.deletion.worker.ProjectDeletionCleanupRunner;
import com.contextflow.support.Pg16TestFixtures;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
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
class ProjectDeletionIntegrationTest {
    private static final UUID DEMO_USER = LocalDemoIdentity.USER_ID;
    private static final Path STORAGE =
            Path.of("target", "deletion-export-test-files").toAbsolutePath();

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>(
                    DockerImageName.parse("pgvector/pgvector:0.8.1-pg16")
                            .asCompatibleSubstituteFor("postgres"));

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        properties.add("spring.datasource.username", POSTGRES::getUsername);
        properties.add("spring.datasource.password", POSTGRES::getPassword);
        properties.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        properties.add("spring.flyway.user", POSTGRES::getUsername);
        properties.add("spring.flyway.password", POSTGRES::getPassword);
        properties.add("contextflow.export.storage-directory", STORAGE::toString);
    }

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final ExportFileStorage exportFileStorage;
    private final ProjectDeletionCleanupRunner cleanupRunner;

    private UUID projectId;

    @BeforeEach
    void resetData() {
        jdbc.update("DELETE FROM contextflow.operation_receipts");
        jdbc.update("DELETE FROM contextflow.user_usage_counters");
        jdbc.update("DELETE FROM contextflow.export_jobs");
        jdbc.update("DELETE FROM contextflow.sot_decisions");
        jdbc.update("DELETE FROM contextflow.projects");
        projectId = Pg16TestFixtures.insertProject(jdbc, DEMO_USER, "Alpha Project", "ACTIVE");
        Pg16TestFixtures.insertIndexGeneration(jdbc, projectId, "ACTIVE");
    }

    @Test
    void previewCountsAffectedResourcesWithoutMutatingState() throws Exception {
        UUID convId = Pg16TestFixtures.insertConversation(jdbc, projectId, "Architecture");
        UUID stage1 = Pg16TestFixtures.insertMainStage(jdbc, projectId, convId, 1, "Stage 1");
        UUID stage2 = Pg16TestFixtures.insertMainStage(jdbc, projectId, convId, 2, "Stage 2");
        UUID turn1 =
                Pg16TestFixtures.insertTurn(
                        jdbc, DEMO_USER, projectId, convId, stage1, null, 1, "Q1", "A1");
        UUID branch1 =
                Pg16TestFixtures.insertSubBranch(jdbc, projectId, convId, stage1, turn1, "Side");
        Pg16TestFixtures.insertTurn(
                jdbc, DEMO_USER, projectId, convId, stage1, branch1, 1, "SQ1", "SA1");
        Pg16TestFixtures.insertTurn(
                jdbc, DEMO_USER, projectId, convId, stage2, null, 1, "Q2", "A2");

        Pg16TestFixtures.insertKnowledgeItem(
                jdbc, projectId, "CONDENSED_CONTEXT_NOTE", "Note 1", "Body 1", true);
        Pg16TestFixtures.insertKnowledgeItem(
                jdbc, projectId, "PROMOTED_QUOTE", "Quote 1", "Body 2", true);
        Pg16TestFixtures.insertKnowledgeItem(
                jdbc, projectId, "CONDENSED_CONTEXT_NOTE", "SoftDeleted", "Body 3", false);

        jdbc.update(
                """
                INSERT INTO contextflow.sot_decisions (
                    id, project_id, title, scope_description, decision_content, confirmed_by_user_id
                ) VALUES (?, ?, 'Use PG16', 'Database', 'PostgreSQL 16', ?)
                """,
                UUID.randomUUID(),
                projectId,
                DEMO_USER);
        jdbc.update(
                """
                INSERT INTO contextflow.export_jobs (
                    id, user_id, project_id, export_scope, export_format, status
                ) VALUES (?, ?, ?, 'PROJECT_ARCHIVE', 'MARKDOWN', 'COMPLETED')
                """,
                UUID.randomUUID(),
                DEMO_USER,
                projectId);

        mvc.perform(get("/api/v1/projects/{projectId}/deletion-preview", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.projectName").value("Alpha Project"))
                .andExpect(jsonPath("$.conversationCount").value(1))
                .andExpect(jsonPath("$.mainStageCount").value(2))
                .andExpect(jsonPath("$.subBranchCount").value(1))
                .andExpect(jsonPath("$.turnCount").value(3))
                .andExpect(jsonPath("$.activeKnowledgeItemCount").value(2))
                .andExpect(jsonPath("$.sotDecisionCount").value(1))
                .andExpect(jsonPath("$.exportJobCount").value(1));

        String status =
                jdbc.queryForObject(
                        "SELECT status FROM contextflow.projects WHERE id = ?",
                        String.class,
                        projectId);
        assertThat(status).isEqualTo("ACTIVE");
    }

    @Test
    void deleteRejectsMismatchedProjectName() throws Exception {
        mvc.perform(
                        delete("/api/v1/projects/{projectId}", projectId)
                                .header("Idempotency-Key", "bad-name-1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"confirmProjectName\":\"Wrong Name\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        String status =
                jdbc.queryForObject(
                        "SELECT status FROM contextflow.projects WHERE id = ?",
                        String.class,
                        projectId);
        assertThat(status).isEqualTo("ACTIVE");
    }

    @Test
    void
            deleteTransitionsToDeletingCancelsOpenChatReplaysIdempotentlyAndCleansUpPreservingUserCounters()
                    throws Exception {
        UUID convId = Pg16TestFixtures.insertConversation(jdbc, projectId, "Design");
        UUID stageId = Pg16TestFixtures.insertMainStage(jdbc, projectId, convId, 1, "Stage 1");
        UUID epochId = insertActiveEpoch(projectId, convId, stageId);
        UUID openReqId = insertOpenChatRequest(projectId, convId, stageId, epochId);

        UUID exportId = UUID.randomUUID();
        String storageKey = ExportFileStorage.keyFor(exportId, ExportFormat.MARKDOWN);
        exportFileStorage.write(storageKey, "# Archive\n".getBytes(StandardCharsets.UTF_8));
        assertThat(exportFileStorage.find(storageKey)).isPresent();

        jdbc.update(
                """
                INSERT INTO contextflow.export_jobs (
                    id, user_id, project_id, export_scope, export_format, status, storage_object_key, file_size_bytes
                ) VALUES (?, ?, ?, 'PROJECT_ARCHIVE', 'MARKDOWN', 'COMPLETED', ?, 10)
                """,
                exportId,
                DEMO_USER,
                projectId,
                storageKey);
        Pg16TestFixtures.insertTombstone(
                jdbc, projectId, "TURN", UUID.randomUUID(), "Deleted turn");
        insertUsageRecord(projectId, convId);
        jdbc.update(
                """
                INSERT INTO contextflow.user_usage_counters (
                    user_id, period_key, total_input_tokens, total_output_tokens, total_requests
                ) VALUES (?, '2026-12', 100, 50, 7)
                """,
                DEMO_USER);

        String body =
                mvc.perform(
                                delete("/api/v1/projects/{projectId}", projectId)
                                        .header("Idempotency-Key", "del-proj-1")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"confirmProjectName\":\"Alpha Project\"}"))
                        .andExpect(status().isAccepted())
                        .andExpect(jsonPath("$.projectId").value(projectId.toString()))
                        .andExpect(jsonPath("$.status").value("DELETING"))
                        .andExpect(jsonPath("$.deletionSessionId").isNotEmpty())
                        .andExpect(jsonPath("$.jobId").isNotEmpty())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);

        JsonNode accepted = json.readTree(body);
        UUID sessionId = UUID.fromString(accepted.get("deletionSessionId").asText());
        UUID jobId = UUID.fromString(accepted.get("jobId").asText());

        assertThat(
                        jdbc.queryForObject(
                                "SELECT status FROM contextflow.projects WHERE id = ?",
                                String.class,
                                projectId))
                .isEqualTo("DELETING");
        assertThat(
                        jdbc.queryForObject(
                                "SELECT status FROM contextflow.ai_requests WHERE id = ?",
                                String.class,
                                openReqId))
                .isEqualTo("CANCELLED");
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM contextflow.ai_request_events WHERE request_id = ? AND event_type = 'request.cancelled'",
                                Integer.class,
                                openReqId))
                .isEqualTo(1);

        // Subsequent reads are blocked while DELETING.
        mvc.perform(get("/api/v1/projects/{projectId}", projectId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("PROJECT_DELETING"));

        // Replay with same Idempotency-Key returns same 202 response.
        mvc.perform(
                        delete("/api/v1/projects/{projectId}", projectId)
                                .header("Idempotency-Key", "del-proj-1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"confirmProjectName\":\"Alpha Project\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.deletionSessionId").value(sessionId.toString()))
                .andExpect(jsonPath("$.jobId").value(jobId.toString()));

        // Reusing same Idempotency-Key with a different payload returns 409 IDEMPOTENCY_KEY_REUSED.
        mvc.perform(
                        delete("/api/v1/projects/{projectId}", projectId)
                                .header("Idempotency-Key", "del-proj-1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"confirmProjectName\":\"Different Name\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("IDEMPOTENCY_KEY_REUSED"));

        assertThat(cleanupRunner.runNext()).isTrue();
        assertThat(exportFileStorage.find(storageKey)).isEmpty();
        assertThat(
                        jdbc.queryForObject(
                                "SELECT status FROM contextflow.projects WHERE id = ?",
                                String.class,
                                projectId))
                .isEqualTo("DELETED");
        assertThat(
                        jdbc.queryForObject(
                                "SELECT status FROM contextflow.deletion_sessions WHERE id = ?",
                                String.class,
                                sessionId))
                .isEqualTo("COMPLETED");
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM contextflow.conversations WHERE project_id = ?",
                                Integer.class,
                                projectId))
                .isZero();
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM contextflow.tombstones WHERE project_id = ?",
                                Integer.class,
                                projectId))
                .isZero();
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM contextflow.ai_usage_records WHERE contextflow_project_id = ?",
                                Integer.class,
                                projectId))
                .isZero();
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM contextflow.export_jobs WHERE project_id = ?",
                                Integer.class,
                                projectId))
                .isZero();
        assertThat(
                        jdbc.queryForObject(
                                "SELECT total_requests FROM contextflow.user_usage_counters WHERE user_id = ? AND period_key = '2026-12'",
                                Long.class,
                                DEMO_USER))
                .isEqualTo(7L);

        // DELETED project returns 404.
        mvc.perform(get("/api/v1/projects/{projectId}", projectId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));

        // Replay after DELETED still returns cached 202 receipt.
        mvc.perform(
                        delete("/api/v1/projects/{projectId}", projectId)
                                .header("Idempotency-Key", "del-proj-1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"confirmProjectName\":\"Alpha Project\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.deletionSessionId").value(sessionId.toString()));
    }

    @Test
    void otherUserCannotPreviewOrDeleteProject() throws Exception {
        UUID otherUser = UUID.randomUUID();
        Pg16TestFixtures.ensureUser(jdbc, otherUser, "other@example.com", "Other User");
        UUID otherProject = Pg16TestFixtures.insertProject(jdbc, otherUser, "Secret", "ACTIVE");

        mvc.perform(get("/api/v1/projects/{projectId}/deletion-preview", otherProject))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));

        mvc.perform(
                        delete("/api/v1/projects/{projectId}", otherProject)
                                .header("Idempotency-Key", "other-proj-del")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"confirmProjectName\":\"Secret\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
    }

    private UUID insertActiveEpoch(UUID projId, UUID convId, UUID stageId) throws Exception {
        UUID epochId = UUID.randomUUID();
        byte[] compatKey =
                MessageDigest.getInstance("SHA-256")
                        .digest("compat".getBytes(StandardCharsets.UTF_8));
        jdbc.update(
                """
                INSERT INTO contextflow.continuity_epochs (
                    id, project_id, conversation_id, main_stage_id, route_kind, route_id,
                    epoch_no, status, provider, api_interface, model, compatibility_key
                ) VALUES (?, ?, ?, ?, 'MAIN', ?, 1, 'ACTIVE', 'GEMINI', 'INTERACTIONS', 'gemini-3.8-flash', ?)
                """,
                epochId,
                projId,
                convId,
                stageId,
                stageId,
                compatKey);
        return epochId;
    }

    private UUID insertOpenChatRequest(UUID projId, UUID convId, UUID stageId, UUID epochId)
            throws Exception {
        UUID requestId = UUID.randomUUID();
        byte[] hash =
                MessageDigest.getInstance("SHA-256")
                        .digest(requestId.toString().getBytes(StandardCharsets.UTF_8));
        jdbc.update(
                """
                INSERT INTO contextflow.ai_requests (
                    id, user_id, project_id, conversation_id, main_stage_id,
                    route_kind, route_id, epoch_id, idempotency_key, payload_hash,
                    correlation_id, status, queued_input, last_event_id
                ) VALUES (?, ?, ?, ?, ?, 'MAIN', ?, ?, ?, ?, ?, 'ACCEPTED', '{}'::jsonb, 1)
                """,
                requestId,
                DEMO_USER,
                projId,
                convId,
                stageId,
                stageId,
                epochId,
                "open-" + requestId,
                hash,
                UUID.randomUUID());
        return requestId;
    }

    private void insertUsageRecord(UUID projId, UUID convId) {
        jdbc.update(
                """
                INSERT INTO contextflow.ai_usage_records (
                    provider_call_id, correlation_id, contextflow_user_id, contextflow_project_id,
                    source_conversation_id, task_type, provider, api_interface, model,
                    credential_id, credential_version, owner_scope, credential_tier,
                    attempt_number, occurred_at, completed_at, execution_status, usage_status
                ) VALUES (?, ?, ?, ?, ?, 'CHAT_MAIN', 'GEMINI', 'INTERACTIONS', 'gemini-3.8-flash',
                          ?, 1, 'USER', 'PAID', 1, now(), now(), 'COMPLETED', 'AVAILABLE')
                """,
                UUID.randomUUID(),
                UUID.randomUUID(),
                DEMO_USER,
                projId,
                convId,
                UUID.randomUUID());
    }
}
