package com.contextflow.admin.user.repository;

import com.contextflow.admin.user.dto.AdminUserResponse;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AdminUserRepository {

    private static final String USER_SELECT =
            """
            SELECT
                u.id,
                u.email,
                u.display_name,
                (u.password_hash IS NOT NULL) AS has_password,
                EXISTS (
                    SELECT 1
                    FROM contextflow.user_oauth_accounts o
                    WHERE o.user_id = u.id
                      AND o.provider = 'GOOGLE'
                ) AS has_google,
                u.role,
                u.status,
                u.created_at,
                u.updated_at
            """;

    private static final RowMapper<AdminUserResponse> USER_ROW_MAPPER =
            (rs, rowNum) -> {
                List<String> loginMethods = new ArrayList<>();
                if (rs.getBoolean("has_password")) {
                    loginMethods.add("PASSWORD");
                }
                if (rs.getBoolean("has_google")) {
                    loginMethods.add("GOOGLE");
                }
                Timestamp createdAt = rs.getTimestamp("created_at");
                Timestamp updatedAt = rs.getTimestamp("updated_at");
                return new AdminUserResponse(
                        rs.getObject("id", UUID.class),
                        rs.getString("email"),
                        rs.getString("display_name"),
                        loginMethods,
                        rs.getString("role"),
                        rs.getString("status"),
                        createdAt.toInstant(),
                        updatedAt.toInstant());
            };

    private final JdbcTemplate jdbcTemplate;

    public Page<AdminUserResponse> search(
            String email, String role, String status, Pageable pageable) {

        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> parameters = new ArrayList<>();

        if (email != null && !email.isBlank()) {
            String escaped =
                    email.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
            where.append(" AND LOWER(u.email) LIKE LOWER(?) ESCAPE '\\'");
            parameters.add("%" + escaped + "%");
        }

        if (role != null && !role.isBlank()) {
            where.append(" AND u.role = ?");
            parameters.add(role);
        }

        if (status != null && !status.isBlank()) {
            where.append(" AND u.status = ?");
            parameters.add(status);
        }

        String fromAndWhere = " FROM contextflow.users u" + where;

        Long total =
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*)" + fromAndWhere, Long.class, parameters.toArray());

        String sql =
                USER_SELECT + fromAndWhere + " ORDER BY u.created_at DESC, u.id LIMIT ? OFFSET ?";

        List<Object> queryParameters = new ArrayList<>(parameters);
        queryParameters.add(pageable.getPageSize());
        queryParameters.add(pageable.getOffset());

        List<AdminUserResponse> users =
                jdbcTemplate.query(sql, USER_ROW_MAPPER, queryParameters.toArray());

        return new PageImpl<>(users, pageable, total == null ? 0 : total);
    }

    public Optional<AdminUserResponse> findById(UUID userId) {
        List<AdminUserResponse> results =
                jdbcTemplate.query(
                        USER_SELECT + " FROM contextflow.users u WHERE u.id = ?",
                        USER_ROW_MAPPER,
                        userId);
        return results.stream().findFirst();
    }

    public List<UUID> lockActiveAdminIds() {
        return jdbcTemplate.queryForList(
                """
                SELECT id
                FROM contextflow.users
                WHERE role = 'ADMIN' AND status = 'ACTIVE'
                ORDER BY id
                FOR UPDATE
                """,
                UUID.class);
    }

    public int update(UUID userId, String role, String status) {
        return jdbcTemplate.update(
                """
                UPDATE contextflow.users
                SET role = COALESCE(?, role),
                    status = COALESCE(?, status),
                    updated_at = now()
                WHERE id = ?
                """,
                role,
                status,
                userId);
    }
}
