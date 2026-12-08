package com.contextflow.admin.template.repository;

import com.contextflow.admin.template.dto.IntelligenceTemplateResponse;
import com.contextflow.admin.template.dto.IntelligenceTemplateType;
import com.contextflow.project.dto.RuleEnforcementLevel;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class IntelligenceTemplateRepository {

    private final JdbcTemplate jdbcTemplate;

    public List<IntelligenceTemplateResponse> findAll(IntelligenceTemplateType templateType) {
        StringBuilder sql =
                new StringBuilder(
                        """
                        SELECT id, template_type, name, description, content,
                               default_enforcement_level, created_by_user_id, created_at, updated_at
                        FROM contextflow.intelligence_templates
                        """);
        List<Object> args = new ArrayList<>();
        if (templateType != null) {
            sql.append(" WHERE template_type = ?");
            args.add(templateType.name());
        }
        sql.append(" ORDER BY template_type ASC, updated_at DESC, id ASC");
        return jdbcTemplate.query(sql.toString(), this::mapRow, args.toArray());
    }

    public Optional<IntelligenceTemplateResponse> findById(UUID id) {
        List<IntelligenceTemplateResponse> rows =
                jdbcTemplate.query(
                        """
                        SELECT id, template_type, name, description, content,
                               default_enforcement_level, created_by_user_id, created_at, updated_at
                        FROM contextflow.intelligence_templates
                        WHERE id = ?
                        """,
                        this::mapRow,
                        id);
        return rows.stream().findFirst();
    }

    public List<IntelligenceTemplateResponse> findAllByIds(Collection<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        UUID[] idArray = ids.toArray(UUID[]::new);
        return jdbcTemplate.query(
                con -> {
                    PreparedStatement ps =
                            con.prepareStatement(
                                    """
                                    SELECT id, template_type, name, description, content,
                                           default_enforcement_level, created_by_user_id, created_at, updated_at
                                    FROM contextflow.intelligence_templates
                                    WHERE id = ANY (?)
                                    """);
                    ps.setArray(1, con.createArrayOf("uuid", idArray));
                    return ps;
                },
                this::mapRow);
    }

    public IntelligenceTemplateResponse insert(
            UUID id,
            IntelligenceTemplateType templateType,
            String name,
            String description,
            String content,
            RuleEnforcementLevel defaultEnforcementLevel,
            UUID createdByUserId) {
        List<IntelligenceTemplateResponse> rows =
                jdbcTemplate.query(
                        """
                        INSERT INTO contextflow.intelligence_templates (
                            id, template_type, name, description, content,
                            default_enforcement_level, created_by_user_id, created_at, updated_at
                        )
                        VALUES (?, ?, ?, ?, ?, ?, ?, now(), now())
                        RETURNING id, template_type, name, description, content,
                                  default_enforcement_level, created_by_user_id, created_at, updated_at
                        """,
                        this::mapRow,
                        id,
                        templateType.name(),
                        name,
                        description,
                        content,
                        defaultEnforcementLevel == null ? null : defaultEnforcementLevel.name(),
                        createdByUserId);
        return rows.getFirst();
    }

    public Optional<IntelligenceTemplateResponse> update(
            UUID id,
            String name,
            String description,
            String content,
            RuleEnforcementLevel defaultEnforcementLevel) {
        List<IntelligenceTemplateResponse> rows =
                jdbcTemplate.query(
                        """
                        UPDATE contextflow.intelligence_templates
                        SET name = ?,
                            description = ?,
                            content = ?,
                            default_enforcement_level = ?,
                            updated_at = now()
                        WHERE id = ?
                        RETURNING id, template_type, name, description, content,
                                  default_enforcement_level, created_by_user_id, created_at, updated_at
                        """,
                        this::mapRow,
                        name,
                        description,
                        content,
                        defaultEnforcementLevel == null ? null : defaultEnforcementLevel.name(),
                        id);
        return rows.stream().findFirst();
    }

    public int deleteById(UUID id) {
        return jdbcTemplate.update(
                "DELETE FROM contextflow.intelligence_templates WHERE id = ?", id);
    }

    private IntelligenceTemplateResponse mapRow(ResultSet rs, int rowNum) throws SQLException {
        String level = rs.getString("default_enforcement_level");
        return IntelligenceTemplateResponse.builder()
                .id(rs.getObject("id", UUID.class))
                .templateType(IntelligenceTemplateType.valueOf(rs.getString("template_type")))
                .name(rs.getString("name"))
                .description(rs.getString("description"))
                .content(rs.getString("content"))
                .defaultEnforcementLevel(level == null ? null : RuleEnforcementLevel.valueOf(level))
                .createdByUserId(rs.getObject("created_by_user_id", UUID.class))
                .createdAt(rs.getTimestamp("created_at").toInstant())
                .updatedAt(rs.getTimestamp("updated_at").toInstant())
                .build();
    }
}
