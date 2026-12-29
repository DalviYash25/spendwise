package com.spendwise.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.spendwise.common.exception.TooManyRequestsException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InMemoryRateLimiterTest {

    private static final class MutableClock extends Clock {
        private Instant current;
        private final ZoneId zone;

        private MutableClock(Instant initial, ZoneId zone) {
            this.current = initial;
            this.zone = zone;
        }

        void advance(Duration duration) {
            this.current = this.current.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new MutableClock(current, zone);
        }

        @Override
        public Instant instant() {
            return current;
        }
    }

    @Test
    void locksOutAfterMaxFailedAttemptsAndResetsOnSuccess() {
        InMemoryRateLimiter limiter = new InMemoryRateLimiter();
        SecurityProperties.RateLimit policy = new SecurityProperties.RateLimit(true, 3, 60, 60);

        String key = "login:127.0.0.1|alice@example.com";
        limiter.recordFailure(key, policy);
        limiter.recordFailure(key, policy);
        assertThatCode(() -> limiter.checkAllowed(key, policy, "Too many attempts")).doesNotThrowAnyException();

        limiter.recordFailure(key, policy);
        assertThatThrownBy(() -> limiter.checkAllowed(key, policy, "Too many attempts"))
            .isInstanceOf(TooManyRequestsException.class)
            .satisfies(ex -> assertThat(((TooManyRequestsException) ex).getRetryAfterSeconds()).isPositive());

        // Different email on same IP is unaffected
        assertThatCode(() -> limiter.checkAllowed("login:127.0.0.1|bob@example.com", policy, "Too many attempts"))
            .doesNotThrowAnyException();

        limiter.reset(key);
        assertThatCode(() -> limiter.checkAllowed(key, policy, "Too many attempts")).doesNotThrowAnyException();
    }

    @Test
    void consumeBlocksOnceThresholdExceeded() {
        InMemoryRateLimiter limiter = new InMemoryRateLimiter();
        SecurityProperties.RateLimit policy = new SecurityProperties.RateLimit(true, 2, 60, 60);

        assertThatCode(() -> limiter.checkAndConsume("register:127.0.0.1", policy, "Rate limited"))
            .doesNotThrowAnyException();
        assertThatCode(() -> limiter.checkAndConsume("register:127.0.0.1", policy, "Rate limited"))
            .doesNotThrowAnyException();
        assertThatThrownBy(() -> limiter.checkAndConsume("register:127.0.0.1", policy, "Rate limited"))
            .isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    void prunesExpiredEntriesUsingPerEntryExpirationWithoutEvictingActiveLongWindows() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-29T10:00:00Z"), ZoneOffset.UTC);
        InMemoryRateLimiter limiter = new InMemoryRateLimiter(clock, 3);

        SecurityProperties.RateLimit longPolicy = new SecurityProperties.RateLimit(true, 2, 300, 300);
        SecurityProperties.RateLimit shortPolicy = new SecurityProperties.RateLimit(true, 5, 10, 10);

        // Lock out long-window entry
        limiter.recordFailure("login:1.1.1.1|long@example.com", longPolicy);
        limiter.recordFailure("login:1.1.1.1|long@example.com", longPolicy);

        // Fill remaining capacity with short-window entries
        limiter.recordFailure("login:2.2.2.2|short1@example.com", shortPolicy);
        limiter.recordFailure("login:3.3.3.3|short2@example.com", shortPolicy);
        assertThat(limiter.trackedKeyCount()).isEqualTo(3);

        // Advance past shortPolicy (10s) but still inside longPolicy (300s)
        clock.advance(Duration.ofSeconds(15));

        // Recording a new short-policy key must prune expired short entries, NOT the active long lockout
        limiter.recordFailure("login:4.4.4.4|short3@example.com", shortPolicy);
        assertThat(limiter.trackedKeyCount()).isEqualTo(2);

        assertThatThrownBy(() -> limiter.checkAllowed("login:1.1.1.1|long@example.com", longPolicy, "Locked"))
            .isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    void enforcesHardUpperBoundAndEvictsNonLockedEntriesFirst() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-29T10:00:00Z"), ZoneOffset.UTC);
        InMemoryRateLimiter limiter = new InMemoryRateLimiter(clock, 3);
        SecurityProperties.RateLimit policy = new SecurityProperties.RateLimit(true, 2, 60, 60);

        // Lock out key1 (should be retained over non-locked keys)
        limiter.recordFailure("login:1.1.1.1|locked@example.com", policy);
        limiter.recordFailure("login:1.1.1.1|locked@example.com", policy);

        clock.advance(Duration.ofSeconds(1));
        limiter.recordFailure("login:2.2.2.2|a@example.com", policy);

        clock.advance(Duration.ofSeconds(1));
        limiter.recordFailure("login:3.3.3.3|b@example.com", policy);
        assertThat(limiter.trackedKeyCount()).isEqualTo(3);

        // Adding a 4th active key must evict oldest non-locked entry and keep size <= maxTrackedKeys
        clock.advance(Duration.ofSeconds(1));
        limiter.recordFailure("login:4.4.4.4|c@example.com", policy);
        assertThat(limiter.trackedKeyCount()).isLessThanOrEqualTo(3);

        // Locked entry must still be enforced
        assertThatThrownBy(() -> limiter.checkAllowed("login:1.1.1.1|locked@example.com", policy, "Locked"))
            .isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    void lazilyRemovesExpiredEntryOnCheckAllowed() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-29T10:00:00Z"), ZoneOffset.UTC);
        InMemoryRateLimiter limiter = new InMemoryRateLimiter(clock, 10);
        SecurityProperties.RateLimit policy = new SecurityProperties.RateLimit(true, 1, 30, 30);

        limiter.recordFailure("login:1.1.1.1|exp@example.com", policy);
        assertThat(limiter.trackedKeyCount()).isEqualTo(1);

        clock.advance(Duration.ofSeconds(31));
        assertThatCode(() -> limiter.checkAllowed("login:1.1.1.1|exp@example.com", policy, "Locked"))
            .doesNotThrowAnyException();
        assertThat(limiter.trackedKeyCount()).isZero();
    }
}
