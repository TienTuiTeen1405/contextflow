package com.contextflow.ai.service;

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
public class WorkspaceGenerationScheduler {
    private final WorkspaceGenerationWorker worker;
    private final AtomicBoolean polling = new AtomicBoolean();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Scheduled(fixedDelayString = "${contextflow.ai.jobs.poll-delay-ms:1000}")
    public void poll() {
        if (polling.compareAndSet(false, true))
            executor.execute(() -> {
                try {
                    worker.runNext();
                } catch (RuntimeException e) {
                    log.warn("Generation job polling failed.");
                } finally {
                    polling.set(false);
                }
            });
    }

    @PreDestroy
    public void stop() {
        executor.shutdownNow();
    }
}
