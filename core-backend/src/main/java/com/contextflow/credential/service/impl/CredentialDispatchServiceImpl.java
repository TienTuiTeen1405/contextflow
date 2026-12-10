package com.contextflow.credential.service.impl;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.credential.crypto.EnvelopeCryptoService;
import com.contextflow.credential.dto.CredentialStatus;
import com.contextflow.credential.dto.DeclaredTier;
import com.contextflow.credential.dto.DisclosureScope;
import com.contextflow.credential.entity.AiCredential;
import com.contextflow.credential.repository.AiCredentialRepository;
import com.contextflow.credential.repository.PrivacyDisclosureAcknowledgementRepository;
import com.contextflow.credential.service.CredentialDispatchService;
import com.contextflow.credential.service.DecryptedCredentialSnapshot;
import com.contextflow.credential.service.PlannedChatPrivacy;
import java.security.GeneralSecurityException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CredentialDispatchServiceImpl implements CredentialDispatchService {
    public static final String DISCLOSURE_VERSION = "v1";
    public static final UUID ENV_PLATFORM_CREDENTIAL_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final List<String> PLATFORM_EMBEDDING_TASKS =
            List.of("QUERY_EMBEDDING", "KB_CHUNK_EMBEDDING");

    private final AiCredentialRepository credentials;
    private final PrivacyDisclosureAcknowledgementRepository acknowledgements;
    private final EnvelopeCryptoService crypto;
    private final Environment environment;

    @Override
    @Transactional(readOnly = true)
    public PlannedChatPrivacy planAndValidateChatPrivacy(UUID userId) {
        AiCredential userCred =
                credentials
                        .findUserCredential(userId, CredentialStatus.ACTIVE)
                        .orElseThrow(() ->
                                new ApiProblem(
                                        ErrorCode.USER_CREDENTIAL_UNAVAILABLE,
                                        "Active user credential is required."));

        Optional<AiCredential> platformOpt = credentials.findActivePlatformCredential();
        DeclaredTier platformTier = resolvePlatformTier(platformOpt);
        DeclaredTier effectiveTier = resolveEffectiveTier(userCred.getDeclaredTier(), platformTier);

        if (effectiveTier.requiresDisclosure()) {
            boolean acknowledged =
                    acknowledgements
                            .findReceipt(
                                    userId,
                                    userCred.getId(),
                                    userCred.getCredentialVersion(),
                                    DISCLOSURE_VERSION,
                                    DisclosureScope.WORKSPACE_OPERATION)
                            .filter(ack -> ack.getEffectiveTier() == effectiveTier)
                            .isPresent();
            if (!acknowledged) {
                throw new ApiProblem(
                        ErrorCode.DISCLOSURE_REQUIRED,
                        "The current Unpaid Services disclosure must be acknowledged.");
            }
        }

        boolean mixedTierWarning =
                userCred.getDeclaredTier() == DeclaredTier.PAID
                        && platformTier != null
                        && platformTier != DeclaredTier.PAID;
        List<String> unpaidTasks =
                platformTier != null && platformTier != DeclaredTier.PAID
                        ? PLATFORM_EMBEDDING_TASKS
                        : List.of();

        return PlannedChatPrivacy.builder()
                .userCredentialId(userCred.getId())
                .userCredentialVersion(userCred.getCredentialVersion())
                .userTier(userCred.getDeclaredTier())
                .platformCredentialId(platformOpt.map(AiCredential::getId).orElse(null))
                .platformCredentialVersion(
                        platformOpt.map(AiCredential::getCredentialVersion).orElse(null))
                .platformTier(platformTier)
                .effectivePrivacyTierPlanned(effectiveTier)
                .mixedTierWarning(mixedTierWarning)
                .platformTasksInUnpaidTier(unpaidTasks)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public DecryptedCredentialSnapshot decryptUserCredentialForDispatch(
            UUID userId, UUID credentialId, long credentialVersion) {
        AiCredential cred =
                credentials
                        .findById(credentialId)
                        .filter(c ->
                                "USER".equals(c.getOwnerScope())
                                        && userId.equals(c.getOwnerUserId())
                                        && c.getCredentialVersion() == credentialVersion)
                        .orElseThrow(() ->
                                new ApiProblem(
                                        ErrorCode.USER_CREDENTIAL_UNAVAILABLE,
                                        "User credential is unavailable."));
        if (cred.getStatus() != CredentialStatus.ACTIVE
                && cred.getStatus() != CredentialStatus.ROTATED) {
            throw new ApiProblem(
                    ErrorCode.USER_CREDENTIAL_UNAVAILABLE,
                    "User credential is no longer valid for dispatch.");
        }
        String apiKey = decryptSecret(userId, cred);
        return toSnapshot(cred, apiKey);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isUserCredentialCommittable(
            UUID userId, UUID credentialId, long credentialVersion) {
        return credentials
                .findById(credentialId)
                .filter(c ->
                        "USER".equals(c.getOwnerScope())
                                && userId.equals(c.getOwnerUserId())
                                && c.getCredentialVersion() == credentialVersion)
                .map(c ->
                        c.getStatus() == CredentialStatus.ACTIVE
                                || (c.getStatus() == CredentialStatus.ROTATED
                                        && credentials.hasActiveUserCredential(userId)))
                .orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DecryptedCredentialSnapshot> resolveActivePlatformCredentialForDispatch() {
        Optional<AiCredential> platformOpt = credentials.findActivePlatformCredential();
        if (platformOpt.isPresent()) {
            AiCredential cred = platformOpt.get();
            if (cred.getEncryptedSecret() != null && cred.getEncryptedSecret().length > 0) {
                return Optional.of(toSnapshot(cred, decryptSecret(null, cred)));
            }
        }
        String envKey = resolveConfiguredPlatformEnvKey();
        if (envKey == null) {
            return Optional.empty();
        }
        return Optional.of(
                DecryptedCredentialSnapshot.builder()
                        .credentialId(ENV_PLATFORM_CREDENTIAL_ID)
                        .credentialVersion(1L)
                        .ownerScope("PLATFORM")
                        .declaredTier(DeclaredTier.UNKNOWN)
                        .status(CredentialStatus.ACTIVE)
                        .apiKey(envKey)
                        .build());
    }

    DeclaredTier resolvePlatformTier(Optional<AiCredential> platformOpt) {
        if (platformOpt.isPresent()) {
            return platformOpt.get().getDeclaredTier();
        }
        return resolveConfiguredPlatformEnvKey() != null ? DeclaredTier.UNKNOWN : null;
    }

    static DeclaredTier resolveEffectiveTier(DeclaredTier userTier, DeclaredTier platformTier) {
        if (userTier == DeclaredTier.FREE || platformTier == DeclaredTier.FREE) {
            return DeclaredTier.FREE;
        }
        if (userTier == DeclaredTier.UNKNOWN || platformTier == DeclaredTier.UNKNOWN) {
            return DeclaredTier.UNKNOWN;
        }
        return DeclaredTier.PAID;
    }

    private String resolveConfiguredPlatformEnvKey() {
        String configured =
                environment.getProperty(
                        "contextflow.knowledge.outbox.platform-embedding-credential");
        if (configured != null && !configured.isBlank()) {
            return configured.trim();
        }
        String envVal = environment.getProperty("CF_PLATFORM_EMBEDDING_CREDENTIAL");
        return envVal == null || envVal.isBlank() ? null : envVal.trim();
    }

    private String decryptSecret(UUID ownerUserId, AiCredential cred) {
        try {
            byte[] plain =
                    crypto.decrypt(
                            ownerUserId,
                            cred.getId(),
                            cred.getKekVersion(),
                            cred.getEncryptedSecret(),
                            cred.getWrappedDek());
            try {
                return new String(plain, UTF_8);
            } finally {
                java.util.Arrays.fill(plain, (byte) 0);
            }
        } catch (GeneralSecurityException ex) {
            throw new ApiProblem(
                    ErrorCode.USER_CREDENTIAL_UNAVAILABLE,
                    "Unable to decrypt credential for provider dispatch.");
        }
    }

    private static DecryptedCredentialSnapshot toSnapshot(AiCredential cred, String apiKey) {
        return DecryptedCredentialSnapshot.builder()
                .credentialId(cred.getId())
                .credentialVersion(cred.getCredentialVersion())
                .ownerScope(cred.getOwnerScope())
                .declaredTier(cred.getDeclaredTier())
                .googleCloudProjectRef(cred.getGoogleCloudProjectRef())
                .status(cred.getStatus())
                .apiKey(apiKey)
                .build();
    }
}
