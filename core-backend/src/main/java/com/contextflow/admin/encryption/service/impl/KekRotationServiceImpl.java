package com.contextflow.admin.encryption.service.impl;

import com.contextflow.admin.encryption.dto.KekRotationJobResponse;
import com.contextflow.admin.encryption.repository.KekRotationJobRepository;
import com.contextflow.admin.encryption.service.KekRotationService;
import com.contextflow.admin.security.AdminAccessGuard;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.credential.crypto.EnvelopeCryptoService;
import java.security.GeneralSecurityException;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class KekRotationServiceImpl implements KekRotationService {

    private final AdminAccessGuard adminAccessGuard;
    private final KekRotationJobRepository jobRepository;
    private final EnvelopeCryptoService crypto;

    @Override
    public KekRotationJobResponse enqueueRotation(UUID correlationId) {
        UUID adminUserId = adminAccessGuard.requireAdmin();

        final String targetVersion;
        try {
            targetVersion = crypto.getCurrentKekVersion();
            crypto.validateKek(targetVersion);
        } catch (GeneralSecurityException exception) {
            throw new ApiProblem(
                    ErrorCode.PROVIDER_UNAVAILABLE, "Target encryption key is unavailable.");
        }

        Optional<KekRotationJobResponse> existing = jobRepository.findActiveJob();
        if (existing.isPresent()) {
            return existing.get();
        }

        UUID jobId = UUID.randomUUID();
        try {
            jobRepository.insertPendingJob(jobId, adminUserId, correlationId, targetVersion);
        } catch (DataIntegrityViolationException ignored) {
            return jobRepository
                    .findActiveJob()
                    .orElseThrow(() ->
                            new ApiProblem(
                                    ErrorCode.PROVIDER_UNAVAILABLE,
                                    "Could not schedule KEK rotation job."));
        }

        return jobRepository
                .findById(jobId)
                .orElseThrow(() ->
                        new ApiProblem(
                                ErrorCode.PROVIDER_UNAVAILABLE,
                                "Could not load scheduled KEK rotation job."));
    }

    @Override
    @Transactional(readOnly = true)
    public KekRotationJobResponse getJob(UUID jobId) {
        adminAccessGuard.requireAdmin();
        return jobRepository.findById(jobId).orElseThrow(ApiProblem::missing);
    }
}
