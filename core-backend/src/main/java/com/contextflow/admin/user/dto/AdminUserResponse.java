package com.contextflow.admin.user.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class AdminUserResponse {
    private final UUID id;
    private final String email;
    private final String displayName;
    private final List<String> loginMethods;
    private final String role;
    private final String status;
    private final Instant createdAt;
    private final Instant updatedAt;
}
