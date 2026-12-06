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

        String[] roleAndStatus =
                jdbcTemplate.query(
                        "SELECT role, status FROM contextflow.users WHERE id = ?",
                        resultSet ->
                                resultSet.next()
                                        ? new String[] {
                                            resultSet.getString("role"),
                                            resultSet.getString("status")
                                        }
                                        : null,
                        userId);

        if (roleAndStatus == null) {
            throw new ApiProblem(ErrorCode.FORBIDDEN, "Admin access is required.");
        }
        if ("DISABLED".equals(roleAndStatus[1])) {
            throw new ApiProblem(ErrorCode.ACCOUNT_DISABLED, "User account is disabled.");
        }
        if (!"ADMIN".equals(roleAndStatus[0])) {
            throw new ApiProblem(ErrorCode.FORBIDDEN, "Admin access is required.");
        }

        return userId;
    }
}
