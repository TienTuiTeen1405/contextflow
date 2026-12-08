package com.contextflow.knowledge.worker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class TokenBucketTpmLimiterTest {

    @Test
    void updatingTpmLimitChangesRefillRateWithoutLosingAvailableTokens() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-08T00:00:00Z"));

        Clock clock = new MutableClock(now);

        TokenBucketTpmLimiter limiter = new TokenBucketTpmLimiter(20_000, clock);

        assertThat(limiter.tryConsume(15_000)).isTrue();

        now.set(now.get().plusSeconds(30));

        limiter.updateTokensPerMinute(22_000);

        assertThat(limiter.availableTokens()).isCloseTo(15_000d, within(0.001d));

        now.set(now.get().plusSeconds(60));

        assertThat(limiter.availableTokens()).isCloseTo(22_000d, within(0.001d));

        assertThat(limiter.tryConsume(21_000)).isTrue();
    }

    @Test
    void updatingTpmLimitRejectsNonPositiveValues() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-08T00:00:00Z"));

        TokenBucketTpmLimiter limiter = new TokenBucketTpmLimiter(20_000, new MutableClock(now));

        assertThatThrownBy(() -> limiter.updateTokensPerMinute(0))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(limiter.availableTokens()).isCloseTo(20_000d, within(0.001d));
    }

    private static final class MutableClock extends Clock {

        private final AtomicReference<Instant> now;

        private MutableClock(AtomicReference<Instant> now) {
            this.now = now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now.get();
        }
    }
}
