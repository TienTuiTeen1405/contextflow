package com.contextflow.project.deletion.service.impl;

import com.contextflow.ai.repository.AiRequestEventRecord;
import com.contextflow.ai.service.ActiveStreamCancelRegistry;
import com.contextflow.ai.service.SseEventBroadcaster;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Schedules in-JVM socket abort and SSE publication only after DB cancellation commits. */
@Component
@RequiredArgsConstructor
public class DeletionAbortPublisher {
    private final ActiveStreamCancelRegistry cancelRegistry;
    private final SseEventBroadcaster broadcaster;

    public void publishAfterCommit(List<AiRequestEventRecord> cancelledEvents) {
        if (cancelledEvents == null || cancelledEvents.isEmpty()) {
            return;
        }
        Runnable abortAction =
                () -> {
                    for (AiRequestEventRecord event : cancelledEvents) {
                        cancelRegistry.cancel(event.getRequestId());
                        broadcaster.publish(event);
                    }
                };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            abortAction.run();
                        }
                    });
        } else {
            abortAction.run();
        }
    }
}
