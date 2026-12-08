package com.contextflow.admin.encryption.worker;

import jakarta.annotation.PreDestroy;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "contextflow.ai.worker.scheduling-enabled",
        havingValue = "true",
        matchIfMissing = true)
public class KekRotationWorkerScheduler {

    private final KekRotationWorker worker;
    private final AtomicBoolean polling = new AtomicBoolean();
    private final AtomicBoolean shuttingDown = new AtomicBoolean();
    private final ExecutorService executor =
            Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "kek-rotation-worker");
                thread.setDaemon(true);
                return thread;
            });

    @Value("${contextflow.admin.kek-rotation.scheduling-enabled:true}")
    private boolean kekSchedulingEnabled = true;

    @Scheduled(fixedDelayString = "${contextflow.admin.kek-rotation.poll-delay-ms:1000}")
    public void pollPendingRotations() {
        if (!kekSchedulingEnabled || shuttingDown.get()) {
            return;
        }
        if (polling.compareAndSet(false, true)) {
            executor.execute(() -> {
                try {
                    while (!shuttingDown.get() && worker.processNextJob()) {
                        // Drain queued KEK rotation jobs sequentially.
                    }
                } catch (RuntimeException ex) {
                    if (!shuttingDown.get()) {
                        log.warn(
                                "KEK rotation worker poll failed exc_type={}",
                                ex.getClass().getSimpleName());
                    }
                } finally {
                    polling.set(false);
                }
            });
        }
    }

    @PreDestroy
    public void stop() {
        shuttingDown.set(true);
        executor.shutdownNow();
    }
}
