package com.contextflow.admin.encryption.service.impl;

import com.contextflow.admin.encryption.dto.KekRotationResponse;
import com.contextflow.admin.encryption.service.KekRotationService;
import com.contextflow.admin.security.AdminAccessGuard;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.credential.crypto.EnvelopeCryptoService;
import com.contextflow.credential.entity.AiCredential;
import com.contextflow.credential.repository.AiCredentialRepository;
import com.contextflow.credential.repository.CredentialMutationLock;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class KekRotationServiceImpl implements KekRotationService {
    private final AdminAccessGuard adminAccessGuard;
    private final AiCredentialRepository credentials;
    private final CredentialMutationLock credentialMutationLock;
    private final EnvelopeCryptoService crypto;

    @Override
    @Transactional
    public KekRotationResponse rotate() {
        adminAccessGuard.requireAdmin();

        final String targetVersion;
        try {
            targetVersion = crypto.getCurrentKekVersion();
            crypto.validateKek(targetVersion);
        } catch (GeneralSecurityException exception) {
            throw new ApiProblem(
                    ErrorCode.PROVIDER_UNAVAILABLE, "Target encryption key is unavailable.");
        }

        credentialMutationLock.lockCredentialMutations();

        List<AiCredential> candidates = credentials.findCredentialsForKekRotation();
        int rewrapped = 0;
        int skipped = 0;

        for (AiCredential credential : candidates) {
            if (targetVersion.equals(credential.getKekVersion())) {
                skipped++;
                continue;
            }

            try {
                EnvelopeCryptoService.RewrappedDek result =
                        crypto.rewrap(
                                credential.getOwnerUserId(),
                                credential.getId(),
                                credential.getKekVersion(),
                                credential.getWrappedDek(),
                                targetVersion);

                credential.setWrappedDek(result.getWrappedDek());
                credential.setKekVersion(result.getKekVersion());
                credential.setUpdatedAt(Instant.now());
                rewrapped++;
            } catch (GeneralSecurityException exception) {
                throw new ApiProblem(
                        ErrorCode.PROVIDER_UNAVAILABLE,
                        "Credential encryption key rotation failed.");
            }
        }

        credentials.flush();

        return KekRotationResponse.builder()
                .targetKekVersion(targetVersion)
                .total(candidates.size())
                .rewrapped(rewrapped)
                .blocked(0)
                .skipped(skipped)
                .build();
    }
}
