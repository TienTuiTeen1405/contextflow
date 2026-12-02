package com.contextflow.credential.service.impl;

import com.contextflow.credential.service.CredentialDispatchService;
import com.contextflow.credential.service.DecryptedCredentialSnapshot;
import com.contextflow.knowledge.port.EmbeddingCredentialProvider;
import com.contextflow.knowledge.port.EmbeddingCredentialSnapshot;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Resolves the ACTIVE platform embedding credential from DB first and falls back to the local
 * environment key via {@link CredentialDispatchService}.
 */
@Component
@RequiredArgsConstructor
public class PlatformEmbeddingCredentialProvider implements EmbeddingCredentialProvider {
    private final CredentialDispatchService credentialDispatchService;

    @Override
    public Optional<String> resolvePlatformCredential(UUID projectId) {
        return credentialDispatchService
                .resolveActivePlatformCredentialForDispatch()
                .map(DecryptedCredentialSnapshot::getApiKey);
    }

    @Override
    public Optional<EmbeddingCredentialSnapshot> resolvePlatformCredentialSnapshot(UUID projectId) {
        return credentialDispatchService
                .resolveActivePlatformCredentialForDispatch()
                .map(snap ->
                        EmbeddingCredentialSnapshot.builder()
                                .credentialId(snap.getCredentialId())
                                .credentialVersion(snap.getCredentialVersion())
                                .ownerScope(snap.getOwnerScope())
                                .declaredTier(
                                        snap.getDeclaredTier() != null
                                                ? snap.getDeclaredTier().name()
                                                : "UNKNOWN")
                                .googleCloudProjectRef(snap.getGoogleCloudProjectRef())
                                .apiKey(snap.getApiKey())
                                .build());
    }
}
