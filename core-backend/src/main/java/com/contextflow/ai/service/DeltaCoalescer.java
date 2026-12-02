package com.contextflow.ai.service;

import java.time.Clock;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Buffers assistant text deltas and flushes them to {@code ai_request_events} whenever either
 * {@code maxCodePoints} (200 Unicode characters) or {@code maxDelayMs} (200ms) is reached.
 */
public final class DeltaCoalescer {
    private final int maxCodePoints;
    private final long maxDelayMs;
    private final Clock clock;
    private final Consumer<String> flushConsumer;

    private final StringBuilder buffer = new StringBuilder();
    private int bufferedCodePoints;
    private long firstDeltaAtMs = -1L;

    public DeltaCoalescer(
            int maxCodePoints, long maxDelayMs, Clock clock, Consumer<String> flushConsumer) {
        this.maxCodePoints = Math.max(1, maxCodePoints);
        this.maxDelayMs = Math.max(0L, maxDelayMs);
        this.clock = Objects.requireNonNull(clock, "clock");
        this.flushConsumer = Objects.requireNonNull(flushConsumer, "flushConsumer");
    }

    public void accept(String delta) {
        if (delta == null || delta.isEmpty()) {
            return;
        }
        String chunkToFlush = null;
        synchronized (this) {
            long nowMs = clock.millis();
            if (buffer.isEmpty()) {
                firstDeltaAtMs = nowMs;
            }
            buffer.append(delta);
            bufferedCodePoints += delta.codePointCount(0, delta.length());
            if (bufferedCodePoints >= maxCodePoints || (nowMs - firstDeltaAtMs) >= maxDelayMs) {
                chunkToFlush = drainLocked();
            }
        }
        if (chunkToFlush != null) {
            flushConsumer.accept(chunkToFlush);
        }
    }

    public void flushIfDue() {
        String chunkToFlush = null;
        synchronized (this) {
            if (!buffer.isEmpty() && (clock.millis() - firstDeltaAtMs) >= maxDelayMs) {
                chunkToFlush = drainLocked();
            }
        }
        if (chunkToFlush != null) {
            flushConsumer.accept(chunkToFlush);
        }
    }

    public void flush() {
        String chunkToFlush;
        synchronized (this) {
            if (buffer.isEmpty()) {
                return;
            }
            chunkToFlush = drainLocked();
        }
        flushConsumer.accept(chunkToFlush);
    }

    private String drainLocked() {
        String out = buffer.toString();
        buffer.setLength(0);
        bufferedCodePoints = 0;
        firstDeltaAtMs = -1L;
        return out;
    }
}
