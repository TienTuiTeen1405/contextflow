package com.contextflow.admin.credential.dto;

import com.contextflow.credential.dto.CredentialStatus;
import com.contextflow.credential.dto.DeclaredTier;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AdminPlatformCredentialResponse {
    private final UUID credentialId;
    private final Long credentialVersion;
    private final CredentialStatus status;
    private final String maskedLabel;
    private final DeclaredTier declaredTier;
    private final String googleCloudProjectRef;
    private final Instant verifiedAt;
    private final Instant createdAt;
    private final Instant updatedAt;
}
