package com.contextflow.ai.service;

import com.contextflow.ai.config.ChatWorkerProperties;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "contextflow.ai.worker.scheduling-enabled",
        havingValue = "true",
        matchIfMissing = true)
public class ChatWorkerScheduler {
    private final ChatBackgroundWorker worker;
    private final ChatWorkerProperties properties;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onChatRequestAccepted(ChatRequestAcceptedEvent event) {
        executor.execute(() -> {
            try {
                worker.processSpecificAccepted(event.getRequestId());
            } catch (RuntimeException ex) {
                log.warn("Async dispatch failed for chat request {}", event.getRequestId(), ex);
            }
        });
    }

    @Scheduled(fixedDelayString = "${contextflow.ai.worker.poll-delay-ms:250}")
    public void pollAcceptedAndExpiredLeases() {
        try {
            worker.reclaimExpiredLeases();
            int limit = Math.max(1, properties.getWorkerThreads());
            for (int i = 0; i < limit; i++) {
                if (!worker.processNextAccepted()) {
                    break;
                }
            }
        } catch (RuntimeException ex) {
            log.warn("Chat worker poll cycle failed", ex);
        }
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }
}
