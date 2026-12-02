package com.contextflow.ai.repository;

import com.contextflow.ai.service.ContinuityEpochRecord;
import com.contextflow.ai.service.TaskModelConfig;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ContinuityEpochRepository {
    private final JdbcTemplate jdbcTemplate;

    public Optional<TaskModelConfig> findTaskModel(String taskType) {
        List<TaskModelConfig> rows =
                jdbcTemplate.query(
                        """
                        SELECT task_type, credential_owner_scope, api_interface,
                               primary_model, fallback_model, is_enabled
                        FROM contextflow.task_model_registry
                        WHERE task_type = ?
                        """,
                        (rs, idx) ->
                                TaskModelConfig.builder()
                                        .taskType(rs.getString("task_type"))
                                        .credentialOwnerScope(
                                                rs.getString("credential_owner_scope"))
                                        .apiInterface(rs.getString("api_interface"))
                                        .primaryModel(rs.getString("primary_model"))
                                        .fallbackModel(rs.getString("fallback_model"))
                                        .enabled(rs.getBoolean("is_enabled"))
                                        .build(),
                        taskType);
        return rows.stream().findFirst();
    }

    public Optional<ContinuityEpochRecord> findActiveForUpdate(UUID mainStageId, UUID subBranchId) {
        String sql =
                subBranchId == null
                        ? """
                        SELECT id, project_id, conversation_id, main_stage_id, sub_branch_id,
                               route_kind, route_id, epoch_no, status, provider, api_interface,
                               model, compatibility_key
                        FROM contextflow.continuity_epochs
                        WHERE main_stage_id = ? AND sub_branch_id IS NULL AND status = 'ACTIVE'
                        FOR UPDATE
                        """
                        : """
                        SELECT id, project_id, conversation_id, main_stage_id, sub_branch_id,
                               route_kind, route_id, epoch_no, status, provider, api_interface,
                               model, compatibility_key
                        FROM contextflow.continuity_epochs
                        WHERE main_stage_id = ? AND sub_branch_id = ? AND status = 'ACTIVE'
                        FOR UPDATE
                        """;
        List<ContinuityEpochRecord> rows =
                subBranchId == null
                        ? jdbcTemplate.query(sql, this::mapEpoch, mainStageId)
                        : jdbcTemplate.query(sql, this::mapEpoch, mainStageId, subBranchId);
        return rows.stream().findFirst();
    }

    public long findNextEpochNo(UUID mainStageId, UUID subBranchId) {
        Long maxNo =
                subBranchId == null
                        ? jdbcTemplate.queryForObject(
                                """
                                SELECT COALESCE(MAX(epoch_no), 0)
                                FROM contextflow.continuity_epochs
                                WHERE main_stage_id = ? AND sub_branch_id IS NULL
                                """,
                                Long.class,
                                mainStageId)
                        : jdbcTemplate.queryForObject(
                                """
                                SELECT COALESCE(MAX(epoch_no), 0)
                                FROM contextflow.continuity_epochs
                                WHERE main_stage_id = ? AND sub_branch_id = ?
                                """,
                                Long.class,
                                mainStageId,
                                subBranchId);
        return (maxNo == null ? 0L : maxNo) + 1L;
    }

    public void invalidateEpoch(UUID epochId, String reason) {
        jdbcTemplate.update(
                """
                UPDATE contextflow.continuity_epochs
                SET status = 'INVALIDATED', invalidation_reason = ?
                WHERE id = ? AND status = 'ACTIVE'
                """,
                reason,
                epochId);
    }

    public ContinuityEpochRecord insertActiveEpoch(
            UUID projectId,
            UUID conversationId,
            UUID mainStageId,
            UUID subBranchId,
            long epochNo,
            TaskModelConfig config) {
        UUID epochId = UUID.randomUUID();
        String routeKind = subBranchId == null ? "MAIN" : "SUB_BRANCH";
        UUID routeId = subBranchId == null ? mainStageId : subBranchId;
        jdbcTemplate.update(
                """
                INSERT INTO contextflow.continuity_epochs (
                    id, project_id, conversation_id, main_stage_id, sub_branch_id,
                    route_kind, route_id, epoch_no, status,
                    provider, api_interface, model, compatibility_key
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?, ?, ?, ?)
                """,
                epochId,
                projectId,
                conversationId,
                mainStageId,
                subBranchId,
                routeKind,
                routeId,
                epochNo,
                config.getProvider(),
                config.getApiInterface(),
                config.getPrimaryModel(),
                config.getCompatibilityKey());
        return ContinuityEpochRecord.builder()
                .id(epochId)
                .projectId(projectId)
                .conversationId(conversationId)
                .mainStageId(mainStageId)
                .subBranchId(subBranchId)
                .routeKind(routeKind)
                .routeId(routeId)
                .epochNo(epochNo)
                .status("ACTIVE")
                .provider(config.getProvider())
                .apiInterface(config.getApiInterface())
                .model(config.getPrimaryModel())
                .compatibilityKey(config.getCompatibilityKey())
                .build();
    }

    private ContinuityEpochRecord mapEpoch(ResultSet rs, int idx) throws SQLException {
        return ContinuityEpochRecord.builder()
                .id(rs.getObject("id", UUID.class))
                .projectId(rs.getObject("project_id", UUID.class))
                .conversationId(rs.getObject("conversation_id", UUID.class))
                .mainStageId(rs.getObject("main_stage_id", UUID.class))
                .subBranchId(rs.getObject("sub_branch_id", UUID.class))
                .routeKind(rs.getString("route_kind"))
                .routeId(rs.getObject("route_id", UUID.class))
                .epochNo(rs.getLong("epoch_no"))
                .status(rs.getString("status"))
                .provider(rs.getString("provider"))
                .apiInterface(rs.getString("api_interface"))
                .model(rs.getString("model"))
                .compatibilityKey(rs.getBytes("compatibility_key"))
                .build();
    }
}
