package com.contextflow.project.deletion.worker;

import com.contextflow.ai.repository.GenerationJob;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.export.storage.ExportFileStorage;
import com.contextflow.project.deletion.dto.DeletionSessionStatus;
import com.contextflow.project.deletion.repository.DeletionJobRepository;
import com.contextflow.project.deletion.repository.DeletionScopeRepository;
import com.contextflow.project.deletion.repository.DeletionSessionRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class ProjectDeletionCleanupWorker implements ProjectDeletionCleanupRunner {
    private final DeletionJobRepository jobRepository;
    private final DeletionScopeRepository scopeRepository;
    private final DeletionSessionRepository sessionRepository;
    private final ExportFileStorage exportFileStorage;
    private final TransactionTemplate transactions;

    @Override
    public boolean runNext() {
        Optional<GenerationJob> claimed =
                transactions.execute(tx -> jobRepository.claimNextCleanupJob());
        if (claimed == null || claimed.isEmpty()) {
            return false;
        }
        GenerationJob job = claimed.get();
        UUID projectId = job.getProjectId();
        try {
            List<String> exportKeys = scopeRepository.findExportStorageKeysForProject(projectId);
            for (String key : exportKeys) {
                exportFileStorage.delete(key);
            }
            transactions.executeWithoutResult(tx -> finalizeCleanup(job));
        } catch (RuntimeException ex) {
            transactions.executeWithoutResult(tx ->
                    jobRepository.finishJob(
                            projectId,
                            job.getId(),
                            null,
                            "FAILED",
                            ErrorCode.PROVIDER_UNAVAILABLE.name()));
        }
        return true;
    }

    private void finalizeCleanup(GenerationJob job) {
        UUID projectId = job.getProjectId();
        GenerationJob locked =
                jobRepository
                        .findJob(projectId, job.getId(), true)
                        .filter(j ->
                                "PROCESSING".equals(j.getStatus())
                                        && job.getWorkerToken().equals(j.getWorkerToken()))
                        .orElse(null);
        if (locked == null) {
            return;
        }
        scopeRepository.purgeProjectChildData(projectId);
        String rawSessionId = locked.getPayload().path("deletionSessionId").asText("");
        if (!rawSessionId.isBlank()) {
            sessionRepository.updateSessionStatus(
                    projectId,
                    UUID.fromString(rawSessionId),
                    DeletionSessionStatus.COMPLETED,
                    true);
        }
        jobRepository.finishJob(projectId, locked.getId(), null, "COMPLETED", null);
    }
}
