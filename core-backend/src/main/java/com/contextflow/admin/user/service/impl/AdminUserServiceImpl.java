package com.contextflow.admin.user.service.impl;

import com.contextflow.admin.security.AdminAccessGuard;
import com.contextflow.admin.user.dto.AdminUserPatchRequest;
import com.contextflow.admin.user.dto.AdminUserResponse;
import com.contextflow.admin.user.dto.AdminUsersPageResponse;
import com.contextflow.admin.user.repository.AdminUserCommandRepository;
import com.contextflow.admin.user.repository.AdminUserRepository;
import com.contextflow.admin.user.service.AdminUserService;
import com.contextflow.common.api.ApiProblem;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminUserServiceImpl implements AdminUserService {

    private final AdminAccessGuard adminAccessGuard;
    private final AdminUserRepository adminUserRepository;
    private final AdminUserCommandRepository adminUserCommandRepository;

    @Override
    public AdminUsersPageResponse list(
            int page, int size, String email, String role, String status) {

        adminAccessGuard.requireAdmin();

        if (page < 0) {
            throw ApiProblem.invalid("Page must be zero or greater.");
        }

        if (size < 1 || size > 100) {
            throw ApiProblem.invalid("Page size must be between 1 and 100.");
        }

        validateRoleFilter(role);
        validateStatusFilter(status);

        Page<AdminUserResponse> result =
                adminUserRepository.search(
                        email, role, status, PageRequest.of(page, size));

        return new AdminUsersPageResponse(result);
    }

    @Override
    @Transactional
    public AdminUserResponse patch(UUID userId, AdminUserPatchRequest request) {
        adminAccessGuard.requireAdmin();

        if (userId == null || request == null) {
            throw ApiProblem.invalid("User ID and patch request are required.");
        }

        String role = request.getRole();
        String status = request.getStatus();

        validateRoleFilter(role);
        validateStatusFilter(status);

        int updated = adminUserCommandRepository.update(userId, role, status);

        if (updated == 0) {
            throw ApiProblem.missing();
        }

        return adminUserCommandRepository
                .findById(userId)
                .orElseThrow(() -> ApiProblem.missing());
    }

    private void validateRoleFilter(String role) {
        if (role != null && !role.equals("USER") && !role.equals("ADMIN")) {
            throw ApiProblem.invalid("Role must be USER or ADMIN.");
        }
    }

    private void validateStatusFilter(String status) {
        if (status != null
                && !status.equals("ACTIVE")
                && !status.equals("DISABLED")) {
            throw ApiProblem.invalid("Status must be ACTIVE or DISABLED.");
        }
    }
}