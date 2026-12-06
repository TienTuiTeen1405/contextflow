package com.contextflow.admin.user.service;

import com.contextflow.admin.user.dto.AdminUserPatchRequest;
import com.contextflow.admin.user.dto.AdminUserResponse;
import com.contextflow.admin.user.dto.AdminUsersPageResponse;
import java.util.UUID;

public interface AdminUserService {

    AdminUsersPageResponse list(
            int page, int size, String email, String role, String status);

    AdminUserResponse patch(UUID userId, AdminUserPatchRequest request);
}