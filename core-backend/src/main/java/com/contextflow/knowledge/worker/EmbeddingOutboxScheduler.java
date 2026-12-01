package com.contextflow.knowledge.worker;

import com.contextflow.knowledge.dto.OutboxBatchOutcome;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodic driver for {@link EmbeddingOutboxWorker} so queued KB chunks are embedded in the
 * background using fixed-delay polling without overlapping executions.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "contextflow.knowledge.outbox",
        name = "scheduling-enabled",
        havingValue = "true",
        matchIfMissing = true)
public class EmbeddingOutboxScheduler {
    private final EmbeddingOutboxWorker worker;
    private final KnowledgeOutboxProperties properties;

    @Scheduled(
            fixedDelayString = "${contextflow.knowledge.outbox.poll-interval-ms:2000}",
            initialDelayString = "${contextflow.knowledge.outbox.initial-delay-ms:2000}")
    public void pollOutbox() {
        int maxBatches = Math.max(1, properties.getMaxBatchesPerTick());
        for (int i = 0; i < maxBatches; i++) {
            try {
                OutboxBatchOutcome outcome = worker.processNextBatch();
                if (outcome == null || outcome.getClaimedCount() == 0 || outcome.isThrottled()) {
                    return;
                }
            } catch (Exception ex) {
                log.warn(
                        "Embedding outbox scheduled poll failed exc_type={}",
                        ex.getClass().getSimpleName());
                return;
            }
        }
    }
}
