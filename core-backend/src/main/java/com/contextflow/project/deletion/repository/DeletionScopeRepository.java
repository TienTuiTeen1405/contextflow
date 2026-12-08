package com.contextflow.project.deletion.repository;

import com.contextflow.ai.repository.AiRequestEventRecord;
import com.contextflow.ai.repository.AiRequestEventRepository;
import com.contextflow.ai.repository.GenerateSourceTurn;
import com.contextflow.project.deletion.dto.ProjectDeletionPreviewResponse;
import com.contextflow.project.dto.ProjectStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DeletionScopeRepository {
    private final JdbcTemplate jdbc;

    public Optional<ProjectRow> findOwnedProject(UUID projectId, UUID ownerUserId, boolean lock) {
        return jdbc
                .query(
                        """
                        SELECT id, name, status
                        FROM contextflow.projects
                        WHERE id = ? AND owner_user_id = ?
                        """
                                + (lock ? " FOR UPDATE" : ""),
                        this::mapProject,
                        projectId,
                        ownerUserId)
                .stream()
                .findFirst();
    }

    public ProjectDeletionPreviewResponse countProjectResources(
            UUID projectId, String projectName) {
        return ProjectDeletionPreviewResponse.builder()
                .projectId(projectId)
                .projectName(projectName)
                .conversationCount(
                        count(
                                "SELECT count(*) FROM contextflow.conversations WHERE project_id = ?",
                                projectId))
                .mainStageCount(
                        count(
                                "SELECT count(*) FROM contextflow.main_stages WHERE project_id = ?",
                                projectId))
                .subBranchCount(
                        count(
                                "SELECT count(*) FROM contextflow.sub_branches WHERE project_id = ?",
                                projectId))
                .turnCount(
                        count(
                                "SELECT count(*) FROM contextflow.turns WHERE project_id = ?",
                                projectId))
                .activeKnowledgeItemCount(
                        count(
                                "SELECT count(*) FROM contextflow.knowledge_items WHERE project_id = ? AND is_active = true",
                                projectId))
                .sotDecisionCount(
                        count(
                                "SELECT count(*) FROM contextflow.sot_decisions WHERE project_id = ?",
                                projectId))
                .exportJobCount(
                        count(
                                "SELECT count(*) FROM contextflow.export_jobs WHERE project_id = ?",
                                projectId))
                .build();
    }

    public void markProjectStatus(UUID projectId, ProjectStatus status) {
        jdbc.update(
                "UPDATE contextflow.projects SET status = ?, updated_at = now() WHERE id = ?",
                status.name(),
                projectId);
    }

    public List<String> findExportStorageKeysForProject(UUID projectId) {
        return jdbc.queryForList(
                """
                SELECT storage_object_key
                FROM contextflow.export_jobs
                WHERE project_id = ? AND storage_object_key IS NOT NULL
                """,
                String.class,
                projectId);
    }

    public List<AiRequestEventRecord> cancelOpenChatRequestsForProject(
            UUID projectId, String reason) {
        return cancelOpenChatRequests("project_id = ?", reason, projectId);
    }

    public List<AiRequestEventRecord> cancelOpenChatRequestsForConversation(
            UUID projectId, UUID conversationId, String reason) {
        return cancelOpenChatRequests(
                "project_id = ? AND conversation_id = ?", reason, projectId, conversationId);
    }

    public List<AiRequestEventRecord> cancelOpenChatRequestsForStage(
            UUID projectId, UUID stageId, String reason) {
        return cancelOpenChatRequests(
                "project_id = ? AND main_stage_id = ?", reason, projectId, stageId);
    }

    private List<AiRequestEventRecord> cancelOpenChatRequests(
            String predicate, String reason, Object... scopeArgs) {
        Object[] params = Arrays.copyOf(scopeArgs, scopeArgs.length + 1);
        params[scopeArgs.length] = reason;
        String sql =
                """
                WITH locked_requests AS (
                    SELECT id FROM contextflow.ai_requests
                    WHERE %s AND status IN ('ACCEPTED', 'IN_PROGRESS')
                    ORDER BY id
                    FOR UPDATE
                ), cancelled AS (
                    UPDATE contextflow.ai_requests request
                    SET status = 'CANCELLED', finished_at = now(), queued_input = NULL,
                        worker_token = NULL, lease_expires_at = NULL, error_code = NULL,
                        last_event_id = request.last_event_id + 1
                    FROM locked_requests
                    WHERE request.id = locked_requests.id
                      AND request.status IN ('ACCEPTED', 'IN_PROGRESS')
                    RETURNING request.id, request.last_event_id
                ), inserted AS (
                    INSERT INTO contextflow.ai_request_events (request_id, event_id, event_type, payload)
                    SELECT id, last_event_id, 'request.cancelled',
                        jsonb_build_object('requestId', id::text, 'reason', ?)
                    FROM cancelled
                    RETURNING request_id, event_id, event_type, payload::text AS payload_json, created_at
                )
                SELECT request_id, event_id, event_type, payload_json, created_at FROM inserted
                """
                        .formatted(predicate);
        return jdbc.query(sql, AiRequestEventRepository::mapRow, params);
    }

    public void purgeProjectChildData(UUID projectId) {
        jdbc.update(
                "DELETE FROM contextflow.ai_job_provider_steps WHERE project_id = ?", projectId);
        jdbc.update("DELETE FROM contextflow.export_jobs WHERE project_id = ?", projectId);
        jdbc.update("DELETE FROM contextflow.context_box_items WHERE project_id = ?", projectId);
        jdbc.update("DELETE FROM contextflow.sot_decisions WHERE project_id = ?", projectId);
        jdbc.update("DELETE FROM contextflow.embedding_outbox WHERE project_id = ?", projectId);
        jdbc.update("DELETE FROM contextflow.knowledge_chunks WHERE project_id = ?", projectId);
        jdbc.update("DELETE FROM contextflow.knowledge_items WHERE project_id = ?", projectId);
        jdbc.update("DELETE FROM contextflow.index_generations WHERE project_id = ?", projectId);
        jdbc.update("DELETE FROM contextflow.conversations WHERE project_id = ?", projectId);
        jdbc.update("DELETE FROM contextflow.tombstones WHERE project_id = ?", projectId);
        jdbc.update(
                "DELETE FROM contextflow.ai_usage_records WHERE contextflow_project_id = ?",
                projectId);
        jdbc.update(
                "DELETE FROM contextflow.ai_execution_audits WHERE contextflow_project_id = ?",
                projectId);
        jdbc.update("DELETE FROM contextflow.project_rules WHERE project_id = ?", projectId);
        jdbc.update("DELETE FROM contextflow.project_skills WHERE project_id = ?", projectId);
        jdbc.update(
                "UPDATE contextflow.projects SET project_information = NULL, status = 'DELETED', updated_at = now() WHERE id = ?",
                projectId);
    }

    public Optional<ConversationRow> lockConversation(UUID projectId, UUID conversationId) {
        return jdbc
                .query(
                        """
                        SELECT id, status
                        FROM contextflow.conversations
                        WHERE project_id = ? AND id = ?
                        FOR UPDATE
                        """,
                        (rs, i) ->
                                ConversationRow.builder()
                                        .id(rs.getObject("id", UUID.class))
                                        .status(rs.getString("status"))
                                        .build(),
                        projectId,
                        conversationId)
                .stream()
                .findFirst();
    }

    public void updateConversationStatus(UUID projectId, UUID conversationId, String status) {
        jdbc.update(
                "UPDATE contextflow.conversations SET status = ?, updated_at = now() WHERE project_id = ? AND id = ?",
                status,
                projectId,
                conversationId);
    }

    public Optional<MainStageRow> lockMainStageById(UUID projectId, UUID stageId) {
        return jdbc
                .query(
                        """
                        SELECT id, conversation_id, stage_order, title, status, previous_status
                        FROM contextflow.main_stages
                        WHERE project_id = ? AND id = ?
                        FOR UPDATE
                        """,
                        this::mapStage,
                        projectId,
                        stageId)
                .stream()
                .findFirst();
    }

    public Optional<MainStageRow> lockMainStage(UUID projectId, UUID conversationId, UUID stageId) {
        return jdbc
                .query(
                        """
                        SELECT id, conversation_id, stage_order, title, status, previous_status
                        FROM contextflow.main_stages
                        WHERE project_id = ? AND conversation_id = ? AND id = ?
                        FOR UPDATE
                        """,
                        this::mapStage,
                        projectId,
                        conversationId,
                        stageId)
                .stream()
                .findFirst();
    }

    public List<MainStageRow> lockMainStagesForConversation(UUID projectId, UUID conversationId) {
        return jdbc.query(
                """
                SELECT id, conversation_id, stage_order, title, status, previous_status
                FROM contextflow.main_stages
                WHERE project_id = ? AND conversation_id = ?
                ORDER BY stage_order ASC, id ASC
                FOR UPDATE
                """,
                this::mapStage,
                projectId,
                conversationId);
    }

    public void markStageDeletionPreparing(UUID projectId, UUID stageId, String previousStatus) {
        jdbc.update(
                """
                UPDATE contextflow.main_stages
                SET previous_status = ?, status = 'DELETION_PREPARING'
                WHERE project_id = ? AND id = ?
                """,
                previousStatus,
                projectId,
                stageId);
    }

    public void restoreStagePreviousStatus(UUID projectId, UUID stageId, String previousStatus) {
        jdbc.update(
                """
                UPDATE contextflow.main_stages
                SET status = ?, previous_status = NULL
                WHERE project_id = ? AND id = ?
                """,
                previousStatus,
                projectId,
                stageId);
    }

    public List<GenerateSourceTurn> loadMainStageTurns(UUID projectId, UUID stageId) {
        return jdbc.query(
                """
                SELECT t.id, t.sequence_no, t.source_revision,
                       concat_ws(E'\\n', concat('User: ', (
                           SELECT string_agg(CASE b.block->>'type'
                               WHEN 'TEXT' THEN b.block->>'text'
                               WHEN 'QUOTE_REF' THEN coalesce(q.snapshot_text, '[unavailable quote]')
                           END, E'\\n' ORDER BY b.position)
                           FROM jsonb_array_elements(t.user_content_blocks)
                               WITH ORDINALITY AS b(block, position)
                           LEFT JOIN contextflow.turn_quote_references q
                               ON q.project_id = t.project_id AND q.turn_id = t.id
                               AND q.id::text = coalesce(b.block->>'quoteRefId', b.block->>'quote_ref_id')
                       )), concat('Assistant: ', t.assistant_text)) AS turn_text
                FROM contextflow.turns t
                WHERE t.project_id = ? AND t.main_stage_id = ? AND t.sub_branch_id IS NULL
                ORDER BY t.sequence_no ASC
                """,
                (rs, i) ->
                        new GenerateSourceTurn(
                                rs.getObject("id", UUID.class),
                                rs.getLong("sequence_no"),
                                rs.getLong("source_revision"),
                                rs.getString("turn_text")),
                projectId,
                stageId);
    }

    private long count(String sql, UUID projectId) {
        Long value = jdbc.queryForObject(sql, Long.class, projectId);
        return value == null ? 0L : value;
    }

    private ProjectRow mapProject(ResultSet rs, int rowNum) throws SQLException {
        return ProjectRow.builder()
                .id(rs.getObject("id", UUID.class))
                .name(rs.getString("name"))
                .status(ProjectStatus.valueOf(rs.getString("status")))
                .build();
    }

    private MainStageRow mapStage(ResultSet rs, int rowNum) throws SQLException {
        return MainStageRow.builder()
                .id(rs.getObject("id", UUID.class))
                .conversationId(rs.getObject("conversation_id", UUID.class))
                .stageOrder(rs.getInt("stage_order"))
                .title(rs.getString("title"))
                .status(rs.getString("status"))
                .previousStatus(rs.getString("previous_status"))
                .build();
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProjectRow {
        private UUID id;
        private String name;
        private ProjectStatus status;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConversationRow {
        private UUID id;
        private String status;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MainStageRow {
        private UUID id;
        private UUID conversationId;
        private int stageOrder;
        private String title;
        private String status;
        private String previousStatus;
    }
}
