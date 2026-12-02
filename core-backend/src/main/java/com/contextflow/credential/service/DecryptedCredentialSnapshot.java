package com.contextflow.credential.service;

import com.contextflow.credential.dto.CredentialStatus;
import com.contextflow.credential.dto.DeclaredTier;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "apiKey")
public class DecryptedCredentialSnapshot {
    private UUID credentialId;
    private long credentialVersion;
    private String ownerScope;
    private DeclaredTier declaredTier;
    private String googleCloudProjectRef;
    private CredentialStatus status;
    private String apiKey;
}
