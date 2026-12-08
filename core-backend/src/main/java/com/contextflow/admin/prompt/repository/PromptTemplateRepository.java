package com.contextflow.admin.prompt.repository;

import com.contextflow.admin.prompt.dto.AdminPromptTemplateResponse;
import com.contextflow.admin.prompt.dto.PromptTaskType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class PromptTemplateRepository {

    private final JdbcTemplate jdbcTemplate;

    public List<AdminPromptTemplateResponse> findAll(PromptTaskType taskType, boolean activeOnly) {
        StringBuilder sql =
                new StringBuilder(
                        """
                        SELECT id, task_type, version, name, template_body,
                               is_active, updated_by_user_id, created_at
                        FROM contextflow.prompt_templates
                        WHERE 1 = 1
                        """);
        List<Object> args = new ArrayList<>();
        if (taskType != null) {
            sql.append(" AND task_type = ?");
            args.add(taskType.name());
        }
        if (activeOnly) {
            sql.append(" AND is_active = true");
        }
        sql.append(" ORDER BY task_type ASC, version DESC, id ASC");
        return jdbcTemplate.query(sql.toString(), this::mapRow, args.toArray());
    }

    public Optional<AdminPromptTemplateResponse> findById(UUID id) {
        List<AdminPromptTemplateResponse> rows =
                jdbcTemplate.query(
                        """
                        SELECT id, task_type, version, name, template_body,
                               is_active, updated_by_user_id, created_at
                        FROM contextflow.prompt_templates
                        WHERE id = ?
                        """,
                        this::mapRow,
                        id);
        return rows.stream().findFirst();
    }

    public Optional<String> findActiveTemplateBody(String taskType) {
        if (taskType == null || taskType.isBlank()) {
            return Optional.empty();
        }
        List<String> rows =
                jdbcTemplate.query(
                        """
                        SELECT template_body
                        FROM contextflow.prompt_templates
                        WHERE task_type = ?
                          AND is_active = true
                        LIMIT 1
                        """,
                        (rs, rowNum) -> rs.getString("template_body"),
                        taskType.trim());
        return rows.stream().filter(body -> body != null && !body.isBlank()).findFirst();
    }

    public void lockTaskType(PromptTaskType taskType) {
        jdbcTemplate.queryForObject(
                """
                SELECT task_type
                FROM contextflow.task_model_registry
                WHERE task_type = ?
                FOR UPDATE
                """,
                String.class,
                taskType.name());
    }

    public int nextVersion(PromptTaskType taskType) {
        Integer next =
                jdbcTemplate.queryForObject(
                        """
                        SELECT COALESCE(MAX(version), 0) + 1
                        FROM contextflow.prompt_templates
                        WHERE task_type = ?
                        """,
                        Integer.class,
                        taskType.name());
        return next == null ? 1 : next;
    }

    public void deactivateActiveForTask(PromptTaskType taskType, UUID exceptId) {
        if (exceptId == null) {
            jdbcTemplate.update(
                    """
                    UPDATE contextflow.prompt_templates
                    SET is_active = false
                    WHERE task_type = ?
                      AND is_active = true
                    """,
                    taskType.name());
        } else {
            jdbcTemplate.update(
                    """
                    UPDATE contextflow.prompt_templates
                    SET is_active = false
                    WHERE task_type = ?
                      AND is_active = true
                      AND id <> ?
                    """,
                    taskType.name(),
                    exceptId);
        }
    }

    public AdminPromptTemplateResponse insert(
            UUID id,
            PromptTaskType taskType,
            int version,
            String name,
            String templateBody,
            boolean active,
            UUID updatedByUserId) {
        List<AdminPromptTemplateResponse> rows =
                jdbcTemplate.query(
                        """
                        INSERT INTO contextflow.prompt_templates (
                            id, task_type, version, name, template_body,
                            is_active, updated_by_user_id, created_at
                        )
                        VALUES (?, ?, ?, ?, ?, ?, ?, now())
                        RETURNING id, task_type, version, name, template_body,
                                  is_active, updated_by_user_id, created_at
                        """,
                        this::mapRow,
                        id,
                        taskType.name(),
                        version,
                        name,
                        templateBody,
                        active,
                        updatedByUserId);
        return rows.getFirst();
    }

    public Optional<AdminPromptTemplateResponse> activateById(UUID id, UUID updatedByUserId) {
        List<AdminPromptTemplateResponse> rows =
                jdbcTemplate.query(
                        """
                        UPDATE contextflow.prompt_templates
                        SET is_active = true,
                            updated_by_user_id = ?
                        WHERE id = ?
                        RETURNING id, task_type, version, name, template_body,
                                  is_active, updated_by_user_id, created_at
                        """,
                        this::mapRow,
                        updatedByUserId,
                        id);
        return rows.stream().findFirst();
    }

    private AdminPromptTemplateResponse mapRow(ResultSet rs, int rowNum) throws SQLException {
        return AdminPromptTemplateResponse.builder()
                .id(rs.getObject("id", UUID.class))
                .taskType(PromptTaskType.valueOf(rs.getString("task_type")))
                .version(rs.getInt("version"))
                .name(rs.getString("name"))
                .templateBody(rs.getString("template_body"))
                .active(rs.getBoolean("is_active"))
                .updatedByUserId(rs.getObject("updated_by_user_id", UUID.class))
                .createdAt(rs.getTimestamp("created_at").toInstant())
                .build();
    }
}
