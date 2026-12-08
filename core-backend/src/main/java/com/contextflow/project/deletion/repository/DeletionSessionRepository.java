package com.contextflow.project.deletion.repository;

import com.contextflow.project.deletion.dto.DeletionSessionStatus;
import com.contextflow.project.deletion.dto.DeletionStageStatus;
import com.contextflow.project.deletion.dto.DeletionTargetType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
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
public class DeletionSessionRepository {
    private final JdbcTemplate jdbc;

    public DeletionSessionRecord insertSession(
            UUID sessionId,
            UUID projectId,
            UUID userId,
            DeletionTargetType targetType,
            UUID targetId,
            DeletionSessionStatus status,
            String previousConversationStatus) {
        return jdbc.queryForObject(
                """
                INSERT INTO contextflow.deletion_sessions (
                    id, project_id, initiated_by_user_id, target_type, target_id,
                    status, previous_conversation_status, finished_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, NULL)
                RETURNING *
                """,
                this::mapSession,
                sessionId,
                projectId,
                userId,
                targetType.name(),
                targetId,
                status.name(),
                previousConversationStatus);
    }

    public Optional<DeletionSessionRecord> findSession(
            UUID projectId, UUID sessionId, boolean lock) {
        return jdbc
                .query(
                        "SELECT * FROM contextflow.deletion_sessions WHERE project_id = ? AND id = ?"
                                + (lock ? " FOR UPDATE" : ""),
                        this::mapSession,
                        projectId,
                        sessionId)
                .stream()
                .findFirst();
    }

    public DeletionSessionRecord updateSessionStatus(
            UUID projectId, UUID sessionId, DeletionSessionStatus status, boolean finished) {
        return jdbc.queryForObject(
                """
                UPDATE contextflow.deletion_sessions
                SET status = ?,
                    updated_at = now(),
                    finished_at = CASE WHEN ? THEN coalesce(finished_at, now()) ELSE finished_at END
                WHERE project_id = ? AND id = ?
                RETURNING *
                """,
                this::mapSession,
                status.name(),
                finished,
                projectId,
                sessionId);
    }

    public DeletionStageItemRecord insertStageItem(
            UUID id,
            UUID sessionId,
            UUID projectId,
            UUID stageId,
            String previousStageStatus,
            DeletionStageStatus stageStatus,
            UUID condensationJobId) {
        return jdbc.queryForObject(
                """
                INSERT INTO contextflow.deletion_stage_items (
                    id, deletion_session_id, project_id, main_stage_id,
                    previous_stage_status, stage_status, skip_warning_acknowledged, condensation_job_id
                ) VALUES (?, ?, ?, ?, ?, ?, false, ?)
                RETURNING id, deletion_session_id, project_id, main_stage_id, previous_stage_status,
                          stage_status, skip_warning_acknowledged, condensation_job_id, updated_at,
                          NULL::text AS stage_title, NULL::integer AS stage_order
                """,
                this::mapStageItem,
                id,
                sessionId,
                projectId,
                stageId,
                previousStageStatus,
                stageStatus.name(),
                condensationJobId);
    }

    public List<DeletionStageItemRecord> findStageItems(
            UUID projectId, UUID sessionId, boolean lock) {
        return jdbc.query(
                """
                SELECT i.*, m.title AS stage_title, m.stage_order
                FROM contextflow.deletion_stage_items i
                LEFT JOIN contextflow.main_stages m ON m.id = i.main_stage_id AND m.project_id = i.project_id
                WHERE i.project_id = ? AND i.deletion_session_id = ?
                ORDER BY coalesce(m.stage_order, 0), i.id
                """
                        + (lock ? " FOR UPDATE OF i" : ""),
                this::mapStageItem,
                projectId,
                sessionId);
    }

    public Optional<DeletionStageItemRecord> findStageItem(
            UUID projectId, UUID sessionId, UUID stageId, boolean lock) {
        return jdbc
                .query(
                        """
                        SELECT i.*, m.title AS stage_title, m.stage_order
                        FROM contextflow.deletion_stage_items i
                        LEFT JOIN contextflow.main_stages m ON m.id = i.main_stage_id AND m.project_id = i.project_id
                        WHERE i.project_id = ? AND i.deletion_session_id = ? AND i.main_stage_id = ?
                        """
                                + (lock ? " FOR UPDATE OF i" : ""),
                        this::mapStageItem,
                        projectId,
                        sessionId,
                        stageId)
                .stream()
                .findFirst();
    }

    public void updateStageItem(
            UUID projectId,
            UUID sessionId,
            UUID stageId,
            DeletionStageStatus status,
            UUID condensationJobId,
            boolean skipAck) {
        jdbc.update(
                """
                UPDATE contextflow.deletion_stage_items
                SET stage_status = ?,
                    condensation_job_id = ?,
                    skip_warning_acknowledged = ?,
                    updated_at = now()
                WHERE project_id = ? AND deletion_session_id = ? AND main_stage_id = ?
                """,
                status.name(),
                condensationJobId,
                skipAck,
                projectId,
                sessionId,
                stageId);
    }

    public boolean areAllStagesResolved(UUID projectId, UUID sessionId) {
        Integer unresolved =
                jdbc.queryForObject(
                        """
                        SELECT count(*) FROM contextflow.deletion_stage_items
                        WHERE project_id = ? AND deletion_session_id = ?
                          AND stage_status NOT IN ('SAVED', 'SKIPPED')
                        """,
                        Integer.class,
                        projectId,
                        sessionId);
        return unresolved != null && unresolved == 0;
    }

    private DeletionSessionRecord mapSession(ResultSet rs, int rowNum) throws SQLException {
        return DeletionSessionRecord.builder()
                .id(rs.getObject("id", UUID.class))
                .projectId(rs.getObject("project_id", UUID.class))
                .initiatedByUserId(rs.getObject("initiated_by_user_id", UUID.class))
                .targetType(DeletionTargetType.valueOf(rs.getString("target_type")))
                .targetId(rs.getObject("target_id", UUID.class))
                .status(DeletionSessionStatus.valueOf(rs.getString("status")))
                .previousConversationStatus(rs.getString("previous_conversation_status"))
                .createdAt(toInstant(rs.getTimestamp("created_at")))
                .updatedAt(toInstant(rs.getTimestamp("updated_at")))
                .finishedAt(toInstant(rs.getTimestamp("finished_at")))
                .build();
    }

    private DeletionStageItemRecord mapStageItem(ResultSet rs, int rowNum) throws SQLException {
        Integer order = (Integer) rs.getObject("stage_order");
        return DeletionStageItemRecord.builder()
                .id(rs.getObject("id", UUID.class))
                .deletionSessionId(rs.getObject("deletion_session_id", UUID.class))
                .projectId(rs.getObject("project_id", UUID.class))
                .mainStageId(rs.getObject("main_stage_id", UUID.class))
                .previousStageStatus(rs.getString("previous_stage_status"))
                .stageStatus(DeletionStageStatus.valueOf(rs.getString("stage_status")))
                .skipWarningAcknowledged(rs.getBoolean("skip_warning_acknowledged"))
                .condensationJobId(rs.getObject("condensation_job_id", UUID.class))
                .updatedAt(toInstant(rs.getTimestamp("updated_at")))
                .stageTitle(rs.getString("stage_title"))
                .stageOrder(order != null ? order : 0)
                .build();
    }

    private static Instant toInstant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DeletionSessionRecord {
        private UUID id;
        private UUID projectId;
        private UUID initiatedByUserId;
        private DeletionTargetType targetType;
        private UUID targetId;
        private DeletionSessionStatus status;
        private String previousConversationStatus;
        private Instant createdAt;
        private Instant updatedAt;
        private Instant finishedAt;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DeletionStageItemRecord {
        private UUID id;
        private UUID deletionSessionId;
        private UUID projectId;
        private UUID mainStageId;
        private String previousStageStatus;
        private DeletionStageStatus stageStatus;
        private boolean skipWarningAcknowledged;
        private UUID condensationJobId;
        private Instant updatedAt;
        private String stageTitle;
        private int stageOrder;
    }
}
