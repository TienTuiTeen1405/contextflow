package com.contextflow.admin.security;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.identity.service.CurrentUserProvider;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class AdminAccessGuard {
    private final CurrentUserProvider currentUserProvider;
    private final JdbcTemplate jdbcTemplate;

    @Transactional(readOnly = true)
    public UUID requireAdmin() {
        UUID userId = currentUserProvider.getCurrentUserId();

        String role =
                jdbcTemplate.query(
                        "SELECT role FROM contextflow.users WHERE id = ?",
                        resultSet -> resultSet.next() ? resultSet.getString("role") : null,
                        userId);

        if (!"ADMIN".equals(role)) {
            throw new ApiProblem(ErrorCode.FORBIDDEN, "Admin access is required.");
        }

        return userId;
    }
}
