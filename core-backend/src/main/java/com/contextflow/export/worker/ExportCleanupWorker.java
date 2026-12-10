package com.contextflow.export.worker;

import com.contextflow.export.config.ExportProperties;
import com.contextflow.export.dto.ExportStatus;
import com.contextflow.export.entity.ExportJob;
import com.contextflow.export.repository.ExportJobRepository;
import com.contextflow.export.storage.ExportFileStorage;
import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Removes export files that may no longer be downloaded: expired ones, those of a Project being
 * deleted (CF-DEC-051), and leftovers of interrupted jobs.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExportCleanupWorker {
    private final ExportJobRepository jobs;
    private final ExportFileStorage storage;
    private final ExportProperties properties;
    private final Clock clock;

    @Scheduled(initialDelay = 1, fixedDelay = 10, timeUnit = TimeUnit.MINUTES)
    public void purge() {
        Instant now = clock.instant();
        Instant abandonedBefore = now.minus(properties.getProcessingTimeout());
        for (ExportJob job : jobs.findPurgeable(now, abandonedBefore)) {
            try {
                storage.delete(job.getStorageObjectKey());
                jobs.closeWithoutFile(
                        job.getId(),
                        job.getStatus() == ExportStatus.COMPLETED
                                ? ExportStatus.PURGED
                                : ExportStatus.FAILED);
            } catch (RuntimeException ex) {
                // E.g. a file still being downloaded; the next run tries again.
                log.warn(
                        "Export purge failed exportId={} exc_type={}",
                        job.getId(),
                        ex.getClass().getSimpleName());
            }
        }
        storage.deleteOlderThan(abandonedBefore.minus(properties.getFileTtl()));
    }
}
