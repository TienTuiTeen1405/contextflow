package com.contextflow.admin.encryption.worker;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "contextflow.admin.kek-rotation",
        name = "scheduling-enabled",
        havingValue = "true",
        matchIfMissing = true)
public class KekRotationWorkerScheduler {

    private final KekRotationWorker worker;

    @Scheduled(fixedDelayString = "${contextflow.admin.kek-rotation.poll-delay-ms:1000}")
    public void pollPendingRotations() {
        try {
            while (worker.processNextJob()) {
                // Drain queued KEK rotation jobs sequentially.
            }
        } catch (RuntimeException ex) {
            log.warn("KEK rotation worker poll failed exc_type={}", ex.getClass().getSimpleName());
        }
    }
}
