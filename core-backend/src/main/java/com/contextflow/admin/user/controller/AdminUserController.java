package com.contextflow.admin.user.controller;

import com.contextflow.admin.user.dto.AdminUserPatchRequest;
import com.contextflow.admin.user.dto.AdminUserResponse;
import com.contextflow.admin.user.dto.AdminUsersPageResponse;
import com.contextflow.admin.user.service.AdminUserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
@Validated
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping
    public AdminUsersPageResponse list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status) {

        return adminUserService.list(page, size, email, role, status);
    }

    @PatchMapping("/{userId}")
    public AdminUserResponse patch(
            @PathVariable UUID userId,
            @Valid @RequestBody AdminUserPatchRequest request) {

        return adminUserService.patch(userId, request);
    }
}