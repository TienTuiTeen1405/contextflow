package com.contextflow.ai.service;

import com.contextflow.ai.repository.AiRequestEventRecord;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** In-JVM pub/sub fan-out for persisted {@code ai_request_events}. */
@Component
public class SseEventBroadcaster {
    private final Map<UUID, CopyOnWriteArrayList<Consumer<AiRequestEventRecord>>> listeners =
            new ConcurrentHashMap<>();

    public Runnable subscribe(UUID requestId, Consumer<AiRequestEventRecord> listener) {
        listeners.computeIfAbsent(requestId, ignored -> new CopyOnWriteArrayList<>()).add(listener);
        return () -> {
            CopyOnWriteArrayList<Consumer<AiRequestEventRecord>> list = listeners.get(requestId);
            if (list != null) {
                list.remove(listener);
                if (list.isEmpty()) {
                    listeners.remove(requestId, list);
                }
            }
        };
    }

    public void publish(AiRequestEventRecord event) {
        if (event == null) {
            return;
        }
        List<Consumer<AiRequestEventRecord>> current = listeners.get(event.getRequestId());
        if (current == null || current.isEmpty()) {
            return;
        }
        for (Consumer<AiRequestEventRecord> listener : current) {
            try {
                listener.accept(event);
            } catch (RuntimeException ignored) {
                // Individual subscriber teardown must not disrupt other SSE connections or worker
                // writes.
            }
        }
    }

    public void publishAfterCommit(AiRequestEventRecord event) {
        if (event == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            publish(event);
                        }
                    });
        } else {
            publish(event);
        }
    }
}
