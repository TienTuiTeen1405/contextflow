package com.contextflow.admin.encryption.worker;

import com.contextflow.admin.encryption.dto.ClaimedKekRotationJob;
import com.contextflow.admin.encryption.repository.KekRotationJobRepository;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.credential.crypto.EnvelopeCryptoService;
import com.contextflow.credential.entity.AiCredential;
import com.contextflow.credential.repository.AiCredentialRepository;
import com.contextflow.credential.repository.CredentialMutationLock;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Component
@RequiredArgsConstructor
public class KekRotationWorker {

    private static final Duration LEASE_DURATION = Duration.ofSeconds(90);

    private final KekRotationJobRepository jobRepository;
    private final AiCredentialRepository credentials;
    private final CredentialMutationLock credentialMutationLock;
    private final EnvelopeCryptoService crypto;
    private final TransactionTemplate transactionTemplate;

    public boolean processNextJob() {
        UUID workerToken = UUID.randomUUID();
        Optional<ClaimedKekRotationJob> claimedOpt =
                transactionTemplate.execute(status ->
                        jobRepository.claimNextPendingJob(
                                workerToken, Instant.now().plus(LEASE_DURATION)));
        if (claimedOpt == null || claimedOpt.isEmpty()) {
            return false;
        }

        ClaimedKekRotationJob claimed = claimedOpt.get();
        try {
            transactionTemplate.executeWithoutResult(status -> executeRotation(claimed));
        } catch (Exception ex) {
            log.warn(
                    "KEK rotation job {} failed exc_type={}",
                    claimed.getJobId(),
                    ex.getClass().getSimpleName());
            transactionTemplate.executeWithoutResult(status ->
                    jobRepository.failJob(
                            claimed.getJobId(),
                            claimed.getWorkerToken(),
                            ErrorCode.PROVIDER_UNAVAILABLE.name(),
                            claimed.getTargetKekVersion()));
        }
        return true;
    }

    private void executeRotation(ClaimedKekRotationJob claimed) {
        final String targetVersion;
        try {
            targetVersion =
                    claimed.getTargetKekVersion() != null
                                    && !claimed.getTargetKekVersion().isBlank()
                            ? claimed.getTargetKekVersion()
                            : crypto.getCurrentKekVersion();
            crypto.validateKek(targetVersion);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Target encryption key is unavailable.", ex);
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
            } catch (GeneralSecurityException ex) {
                throw new IllegalStateException("Credential encryption key rotation failed.", ex);
            }
        }

        credentials.flush();
        jobRepository.completeJob(
                claimed.getJobId(),
                claimed.getWorkerToken(),
                targetVersion,
                candidates.size(),
                rewrapped,
                0,
                skipped);
    }
}
