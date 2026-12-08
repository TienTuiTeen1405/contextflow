package com.contextflow.project.deletion.worker;

import jakarta.annotation.PreDestroy;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(
        name = "contextflow.ai.worker.scheduling-enabled",
        havingValue = "true",
        matchIfMissing = true)
public class DeletionJobScheduler {
    private final DeletionCondensationRunner condensationRunner;
    private final ProjectDeletionCleanupRunner cleanupRunner;
    private final AtomicBoolean polling = new AtomicBoolean();
    private final ExecutorService executor =
            Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "deletion-job-worker");
                thread.setDaemon(true);
                return thread;
            });

    @Scheduled(fixedDelayString = "${contextflow.ai.jobs.poll-delay-ms:1000}")
    public void poll() {
        if (polling.compareAndSet(false, true)) {
            executor.execute(() -> {
                try {
                    condensationRunner.runNext();
                    cleanupRunner.runNext();
                } catch (RuntimeException ex) {
                    log.warn("Deletion job polling failed.");
                } finally {
                    polling.set(false);
                }
            });
        }
    }

    @PreDestroy
    public void stop() {
        executor.shutdownNow();
    }
}
