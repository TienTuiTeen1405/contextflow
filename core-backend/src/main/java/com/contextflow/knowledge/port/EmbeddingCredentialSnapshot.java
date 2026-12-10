package com.contextflow.knowledge.port;

import java.util.Optional;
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
public class EmbeddingCredentialSnapshot {
    private UUID credentialId;
    private long credentialVersion;
    private String ownerScope;
    private String declaredTier;
    private String googleCloudProjectRef;
    private String apiKey;

    public static Optional<EmbeddingCredentialSnapshot> resolve(
            EmbeddingCredentialProvider provider, UUID projectId) {
        if (provider == null) {
            return Optional.empty();
        }
        Optional<EmbeddingCredentialSnapshot> snap =
                provider.resolvePlatformCredentialSnapshot(projectId);
        if (snap != null && snap.isPresent()) {
            return snap;
        }
        Optional<String> rawKey = provider.resolvePlatformCredential(projectId);
        if (rawKey == null || rawKey.isEmpty() || rawKey.get().isBlank()) {
            return Optional.empty();
        }
        return Optional.of(
                EmbeddingCredentialSnapshot.builder()
                        .credentialId(EmbeddingCredentialProvider.FALLBACK_PLATFORM_CREDENTIAL_ID)
                        .credentialVersion(1L)
                        .ownerScope("PLATFORM")
                        .declaredTier("UNKNOWN")
                        .apiKey(rawKey.get())
                        .build());
    }
}
