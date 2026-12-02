package com.contextflow.knowledge.port;

import java.util.Optional;
import java.util.UUID;

public interface EmbeddingCredentialProvider {
    UUID FALLBACK_PLATFORM_CREDENTIAL_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    Optional<String> resolvePlatformCredential(UUID projectId);

    default Optional<EmbeddingCredentialSnapshot> resolvePlatformCredentialSnapshot(
            UUID projectId) {
        return resolvePlatformCredential(projectId)
                .map(key ->
                        EmbeddingCredentialSnapshot.builder()
                                .credentialId(FALLBACK_PLATFORM_CREDENTIAL_ID)
                                .credentialVersion(1L)
                                .ownerScope("PLATFORM")
                                .declaredTier("UNKNOWN")
                                .apiKey(key)
                                .build());
    }
}
