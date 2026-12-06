package com.contextflow.admin.user.repository;

import com.contextflow.admin.user.dto.AdminUserResponse;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AdminUserCommandRepository {

    private final JdbcTemplate jdbcTemplate;

    public Optional<AdminUserResponse> findById(UUID userId) {
        List<AdminUserResponse> results =
                jdbcTemplate.query(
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
                        FROM contextflow.users u
                        WHERE u.id = ?
                        """,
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
                        },
                        userId);

        return results.stream().findFirst();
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
