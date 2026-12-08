package com.contextflow.admin.credential.service.impl;

import com.contextflow.admin.credential.dto.AdminPlatformCredentialResponse;
import com.contextflow.admin.credential.dto.AdminPlatformCredentialUpsertRequest;
import com.contextflow.admin.credential.dto.AdminPlatformCredentialVerifyRequest;
import com.contextflow.admin.credential.repository.AdminPlatformCredentialRepository;
import com.contextflow.admin.credential.service.AdminPlatformCredentialService;
import com.contextflow.admin.security.AdminAccessGuard;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.credential.client.AiCredentialVerifyClient;
import com.contextflow.credential.crypto.EnvelopeCryptoService;
import com.contextflow.credential.crypto.EnvelopeCryptoService.EncryptedSecret;
import com.contextflow.credential.dto.CredentialStatus;
import com.contextflow.credential.dto.CredentialVerifyResponse;
import com.contextflow.credential.entity.AiCredential;
import com.contextflow.credential.repository.AiCredentialRepository;
import com.contextflow.credential.repository.CredentialMutationLock;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class AdminPlatformCredentialServiceImpl implements AdminPlatformCredentialService {

    private static final String PLATFORM_SCOPE = "PLATFORM";

    private final AdminAccessGuard adminAccessGuard;
    private final AiCredentialRepository credentials;
    private final AdminPlatformCredentialRepository platformCredentialRepository;
    private final CredentialMutationLock credentialMutationLock;
    private final AiCredentialVerifyClient verifyClient;
    private final EnvelopeCryptoService crypto;
    private final TransactionTemplate transactionTemplate;

    @Override
    @Transactional(readOnly = true)
    public AdminPlatformCredentialResponse get() {
        adminAccessGuard.requireAdmin();

        return credentials
                .findActivePlatformCredential()
                .map(AdminPlatformCredentialServiceImpl::toResponse)
                .orElseGet(() -> AdminPlatformCredentialResponse.builder().build());
    }

    @Override
    public CredentialVerifyResponse verify(
            AdminPlatformCredentialVerifyRequest request, UUID correlationId) {
        adminAccessGuard.requireAdmin();

        if (request == null || request.getApiKey() == null || request.getApiKey().isBlank()) {
            throw ApiProblem.invalid("API key is required.");
        }

        return verifyClient.verify(request.getApiKey(), correlationId);
    }

    @Override
    public AdminPlatformCredentialResponse upsert(
            AdminPlatformCredentialUpsertRequest request, UUID correlationId) {
        adminAccessGuard.requireAdmin();

        if (request == null
                || request.getApiKey() == null
                || request.getApiKey().isBlank()
                || request.getDeclaredTier() == null) {
            throw ApiProblem.invalid("API key and declared tier are required.");
        }

        String apiKey = request.getApiKey();
        String projectRef = request.getGoogleCloudProjectRef();

        if (projectRef != null && projectRef.contains(apiKey)) {
            throw ApiProblem.invalid(
                    "Google Cloud project reference must not contain the API key.");
        }

        CredentialVerifyResponse verified = verifyClient.verify(apiKey, correlationId);
        if (!verified.isValid()) {
            throw new ApiProblem(
                    ErrorCode.PLATFORM_CREDENTIAL_UNAVAILABLE,
                    "The Platform API key could not be verified.");
        }

        return transactionTemplate.execute(status -> {
            credentialMutationLock.lockCredentialMutations();

            UUID credentialId = UUID.randomUUID();
            EncryptedSecret encryptedSecret;
            try {
                encryptedSecret = crypto.encrypt(null, credentialId, apiKey);
            } catch (GeneralSecurityException ignored) {
                throw new ApiProblem(
                        ErrorCode.PROVIDER_UNAVAILABLE, "Credential encryption is unavailable.");
            }

            AiCredential next =
                    AiCredential.builder()
                            .id(credentialId)
                            .ownerScope(PLATFORM_SCOPE)
                            .ownerUserId(null)
                            .status(CredentialStatus.ACTIVE)
                            .maskedLabel(mask(apiKey))
                            .encryptedSecret(encryptedSecret.getEncryptedSecret())
                            .wrappedDek(encryptedSecret.getWrappedDek())
                            .kekVersion(encryptedSecret.getKekVersion())
                            .declaredTier(request.getDeclaredTier())
                            .googleCloudProjectRef(projectRef)
                            .verifiedAt(
                                    verified.getCheckedAt() == null
                                            ? null
                                            : verified.getCheckedAt()
                                                    .truncatedTo(ChronoUnit.MICROS))
                            .build();

            return rotateAndSave(next);
        });
    }

    @Override
    @Transactional
    public void delete() {
        adminAccessGuard.requireAdmin();
        credentialMutationLock.lockCredentialMutations();

        credentials
                .findActivePlatformCredential()
                .ifPresent(credential -> {
                    credential.setStatus(CredentialStatus.REMOVED);
                    credential.setEncryptedSecret(new byte[0]);
                    credential.setWrappedDek(new byte[0]);
                    credential.setUpdatedAt(Instant.now().truncatedTo(ChronoUnit.MICROS));
                    credentials.flush();
                });
    }

    private AdminPlatformCredentialResponse rotateAndSave(AiCredential next) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        next.setCredentialVersion(
                Math.addExact(platformCredentialRepository.findLatestPlatformVersion(), 1));
        next.setCreatedAt(now);
        next.setUpdatedAt(now);

        credentials
                .findActivePlatformCredential()
                .ifPresent(previous -> {
                    previous.setStatus(CredentialStatus.ROTATED);
                    previous.setUpdatedAt(now);

                    // Release the partial unique ACTIVE index before inserting the replacement.
                    credentials.flush();
                });

        AiCredential saved = credentials.saveAndFlush(next);
        return toResponse(saved);
    }

    private static AdminPlatformCredentialResponse toResponse(AiCredential credential) {
        return AdminPlatformCredentialResponse.builder()
                .credentialId(credential.getId())
                .credentialVersion(credential.getCredentialVersion())
                .status(credential.getStatus())
                .maskedLabel(credential.getMaskedLabel())
                .declaredTier(credential.getDeclaredTier())
                .googleCloudProjectRef(credential.getGoogleCloudProjectRef())
                .verifiedAt(credential.getVerifiedAt())
                .createdAt(credential.getCreatedAt())
                .updatedAt(credential.getUpdatedAt())
                .build();
    }

    private static String mask(String apiKey) {
        return apiKey.length() < 8 ? "****" : "****" + apiKey.substring(apiKey.length() - 4);
    }
}
