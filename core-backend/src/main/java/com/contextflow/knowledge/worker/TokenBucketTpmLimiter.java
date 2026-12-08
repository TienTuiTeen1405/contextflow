
package com.contextflow.knowledge.worker;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** Thread-safe Token-Bucket TPM rate limiter for embedding outbox dispatches. */
public class TokenBucketTpmLimiter {

    private int capacityTokens;
    private double refillTokensPerMillis;
    private final Clock clock;

    private double availableTokens;
    private Instant lastRefillAt;

    public TokenBucketTpmLimiter(int tokensPerMinute, Clock clock) {
        validateTokensPerMinute(tokensPerMinute);

        this.capacityTokens = tokensPerMinute;
        this.refillTokensPerMillis = tokensPerMinute / 60_000.0;
        this.clock = clock;
        this.availableTokens = tokensPerMinute;
        this.lastRefillAt = clock.instant();
    }

    /**
     * Maintains compatibility with the existing embedding worker.
     */
    public synchronized void updateLimit(int tokensPerMinute) {
        if (tokensPerMinute <= 0 || tokensPerMinute == this.capacityTokens) {
            return;
        }

        updateTokensPerMinute(tokensPerMinute);
    }

    /**
     * Updates the TPM limit without restarting the worker. Existing available tokens are preserved
     * and capped by the new capacity.
     */
    public synchronized void updateTokensPerMinute(int tokensPerMinute) {
        validateTokensPerMinute(tokensPerMinute);

        refill();

        this.capacityTokens = tokensPerMinute;
        this.refillTokensPerMillis = tokensPerMinute / 60_000.0;
        this.availableTokens = Math.min(this.availableTokens, capacityTokens);
    }

    public synchronized boolean tryConsume(int requestedTokens) {
        refill();

        int cost = Math.max(1, Math.min(requestedTokens, capacityTokens));

        if (availableTokens >= cost) {
            availableTokens -= cost;
            return true;
        }

        return false;
    }

    public synchronized Duration estimateWaitDuration(int requestedTokens) {
        refill();

        int cost = Math.max(1, Math.min(requestedTokens, capacityTokens));

        if (availableTokens >= cost) {
            return Duration.ZERO;
        }

        double deficit = cost - availableTokens;
        long millis = Math.max(100L, (long) Math.ceil(deficit / refillTokensPerMillis));

        return Duration.ofMillis(millis);
    }

    public synchronized double availableTokens() {
        refill();
        return availableTokens;
    }

    private void refill() {
        Instant now = clock.instant();
        long elapsedMillis = Duration.between(lastRefillAt, now).toMillis();

        if (elapsedMillis > 0) {
            double added = elapsedMillis * refillTokensPerMillis;

            availableTokens = Math.min(capacityTokens, availableTokens + added);

            lastRefillAt = now;
        }
    }

    private static void validateTokensPerMinute(int tokensPerMinute) {
        if (tokensPerMinute <= 0) {
            throw new IllegalArgumentException("tokensPerMinute must be positive");
        }
    }
}
