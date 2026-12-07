package com.contextflow.admin.taskmodel.repository;

import com.contextflow.admin.taskmodel.dto.AdminTaskModelResponse;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AdminTaskModelRepository {

    private final JdbcTemplate jdbcTemplate;

    private static final String SELECT_COLUMNS =
            """
            SELECT task_type,
                   credential_owner_scope,
                   api_interface,
                   primary_model,
                   fallback_model,
                   is_enabled,
                   updated_by_user_id,
                   updated_at
            FROM contextflow.task_model_registry
            """;

    public List<AdminTaskModelResponse> findAll() {
        return jdbcTemplate.query(SELECT_COLUMNS + " ORDER BY task_type", this::mapRow);
    }

    public AdminTaskModelResponse findByTaskType(String taskType) {
        List<AdminTaskModelResponse> results =
                jdbcTemplate.query(SELECT_COLUMNS + " WHERE task_type = ?", this::mapRow, taskType);

        return results.isEmpty() ? null : results.getFirst();
    }

    public int updateModels(
            String taskType, String primaryModel, String fallbackModel, UUID updatedByUserId) {

        return jdbcTemplate.update(
                """
                UPDATE contextflow.task_model_registry
                SET primary_model = ?,
                    fallback_model = ?,
                    updated_by_user_id = ?,
                    updated_at = now()
                WHERE task_type = ?
                """,
                primaryModel,
                fallbackModel,
                updatedByUserId,
                taskType);
    }

    private AdminTaskModelResponse mapRow(java.sql.ResultSet rs, int rowNum)
            throws java.sql.SQLException {

        return new AdminTaskModelResponse(
                rs.getString("task_type"),
                rs.getString("credential_owner_scope"),
                rs.getString("api_interface"),
                rs.getString("primary_model"),
                rs.getString("fallback_model"),
                rs.getBoolean("is_enabled"),
                rs.getObject("updated_by_user_id", UUID.class),
                rs.getTimestamp("updated_at").toInstant());
    }
}
