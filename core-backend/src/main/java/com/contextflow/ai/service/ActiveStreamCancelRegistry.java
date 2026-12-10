package com.contextflow.ai.service;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Tracks active upstream HTTP streams per requestId so application cancellation or User Credential
 * removal aborts in-flight calls to ai-service immediately.
 */
@Component
public class ActiveStreamCancelRegistry {
    private final ConcurrentHashMap<UUID, Set<Runnable>> handlesByRequest =
            new ConcurrentHashMap<>();
    private final Set<UUID> cancelledRequests = ConcurrentHashMap.newKeySet();

    public Runnable register(UUID requestId, Runnable abortAction) {
        if (cancelledRequests.contains(requestId)) {
            safeRun(abortAction);
            return abortAction;
        }
        handlesByRequest
                .computeIfAbsent(requestId, ignored -> ConcurrentHashMap.newKeySet())
                .add(abortAction);
        if (cancelledRequests.contains(requestId)) {
            safeRun(abortAction);
        }
        return abortAction;
    }

    public void unregister(UUID requestId, Runnable abortAction) {
        handlesByRequest.computeIfPresent(
                requestId,
                (id, set) -> {
                    set.remove(abortAction);
                    return set.isEmpty() ? null : set;
                });
        if (!handlesByRequest.containsKey(requestId)) {
            cancelledRequests.remove(requestId);
        }
    }

    public boolean isCancelled(UUID requestId) {
        return cancelledRequests.contains(requestId);
    }

    public void cancel(UUID requestId) {
        cancelledRequests.add(requestId);
        Set<Runnable> handles = handlesByRequest.getOrDefault(requestId, Collections.emptySet());
        for (Runnable action : Set.copyOf(handles)) {
            safeRun(action);
        }
    }

    private static void safeRun(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ignored) {
            // Best-effort stream socket abort.
        }
    }
}
