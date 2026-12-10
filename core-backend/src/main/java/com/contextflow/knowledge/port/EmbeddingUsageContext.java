package com.contextflow.knowledge.port;

import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;

/** Carries active chat request correlation metadata across ThreadLocal / async retrieval hops. */
public final class EmbeddingUsageContext {
    private static final ThreadLocal<Snapshot> CURRENT = new ThreadLocal<>();

    private EmbeddingUsageContext() {}

    public static void set(Snapshot snapshot) {
        if (snapshot == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(snapshot);
        }
    }

    public static Snapshot current() {
        return CURRENT.get();
    }

    public static void clear() {
        CURRENT.remove();
    }

    @Data
    @AllArgsConstructor
    public static class Snapshot {
        private final UUID correlationId;
        private final UUID userId;
        private final UUID projectId;
        private final UUID conversationId;
    }
}
