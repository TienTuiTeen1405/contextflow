package com.contextflow.admin.quota.repository;

import com.contextflow.admin.quota.dto.AdminQuotaLimitResponse;
import com.contextflow.admin.quota.dto.QuotaScopeType;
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
public class AdminQuotaLimitRepository {

    private final JdbcTemplate jdbcTemplate;

    public List<AdminQuotaLimitResponse> findAll(QuotaScopeType scopeType, UUID scopeId) {
        StringBuilder sql =
                new StringBuilder(
                        """
                        SELECT id, scope_type, scope_id,
                               max_monthly_tokens, max_project_rules, max_project_skills, max_storage_bytes,
                               updated_by_user_id, updated_at
                        FROM contextflow.usage_quota_limits
                        WHERE 1 = 1
                        """);
        List<Object> args = new ArrayList<>();
        if (scopeType != null) {
            sql.append(" AND scope_type = ?");
            args.add(scopeType.name());
        }
        if (scopeId != null) {
            sql.append(" AND scope_id = ?");
            args.add(scopeId);
        }
        sql.append(" ORDER BY scope_type ASC, updated_at DESC, id ASC");
        return jdbcTemplate.query(sql.toString(), this::mapRow, args.toArray());
    }

    public Optional<AdminQuotaLimitResponse> findById(UUID id) {
        List<AdminQuotaLimitResponse> rows =
                jdbcTemplate.query(
                        """
                        SELECT id, scope_type, scope_id,
                               max_monthly_tokens, max_project_rules, max_project_skills, max_storage_bytes,
                               updated_by_user_id, updated_at
                        FROM contextflow.usage_quota_limits
                        WHERE id = ?
                        """,
                        this::mapRow,
                        id);
        return rows.stream().findFirst();
    }

    public AdminQuotaLimitResponse upsert(
            UUID id,
            QuotaScopeType scopeType,
            UUID scopeId,
            Long maxMonthlyTokens,
            Integer maxProjectRules,
            Integer maxProjectSkills,
            Long maxStorageBytes,
            UUID updatedByUserId) {
        List<AdminQuotaLimitResponse> rows =
                jdbcTemplate.query(
                        """
                        INSERT INTO contextflow.usage_quota_limits (
                            id, scope_type, scope_id,
                            max_monthly_tokens, max_project_rules, max_project_skills, max_storage_bytes,
                            updated_by_user_id, updated_at
                        )
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, now())
                        ON CONFLICT (scope_type, scope_id) DO UPDATE
                        SET max_monthly_tokens = EXCLUDED.max_monthly_tokens,
                            max_project_rules = EXCLUDED.max_project_rules,
                            max_project_skills = EXCLUDED.max_project_skills,
                            max_storage_bytes = EXCLUDED.max_storage_bytes,
                            updated_by_user_id = EXCLUDED.updated_by_user_id,
                            updated_at = now()
                        RETURNING id, scope_type, scope_id,
                                  max_monthly_tokens, max_project_rules, max_project_skills, max_storage_bytes,
                                  updated_by_user_id, updated_at
                        """,
                        this::mapRow,
                        id,
                        scopeType.name(),
                        scopeId,
                        maxMonthlyTokens,
                        maxProjectRules,
                        maxProjectSkills,
                        maxStorageBytes,
                        updatedByUserId);
        return rows.getFirst();
    }

    public int deleteById(UUID id) {
        return jdbcTemplate.update("DELETE FROM contextflow.usage_quota_limits WHERE id = ?", id);
    }

    public boolean userExists(UUID userId) {
        Boolean exists =
                jdbcTemplate.queryForObject(
                        "SELECT EXISTS (SELECT 1 FROM contextflow.users WHERE id = ?)",
                        Boolean.class,
                        userId);
        return Boolean.TRUE.equals(exists);
    }

    public boolean projectExists(UUID projectId) {
        Boolean exists =
                jdbcTemplate.queryForObject(
                        "SELECT EXISTS (SELECT 1 FROM contextflow.projects WHERE id = ?)",
                        Boolean.class,
                        projectId);
        return Boolean.TRUE.equals(exists);
    }

    private AdminQuotaLimitResponse mapRow(ResultSet rs, int rowNum) throws SQLException {
        return AdminQuotaLimitResponse.builder()
                .id(rs.getObject("id", UUID.class))
                .scopeType(QuotaScopeType.valueOf(rs.getString("scope_type")))
                .scopeId(rs.getObject("scope_id", UUID.class))
                .maxMonthlyTokens(rs.getObject("max_monthly_tokens", Long.class))
                .maxProjectRules(rs.getObject("max_project_rules", Integer.class))
                .maxProjectSkills(rs.getObject("max_project_skills", Integer.class))
                .maxStorageBytes(rs.getObject("max_storage_bytes", Long.class))
                .updatedByUserId(rs.getObject("updated_by_user_id", UUID.class))
                .updatedAt(rs.getTimestamp("updated_at").toInstant())
                .build();
    }
}
