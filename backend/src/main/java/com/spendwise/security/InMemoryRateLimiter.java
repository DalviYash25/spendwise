package com.spendwise.security;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.spendwise.common.exception.TooManyRequestsException;

/**
 * Single-instance, bounded in-memory fixed-window rate limiter with temporary
 * lockout and per-entry expiration timestamps.
 *
 * <p><strong>Limitations:</strong>
 * <ul>
 *   <li>State is held in local JVM memory and is NOT shared across multiple
 *       backend replicas or preserved across restarts.</li>
 *   <li>Under extreme high-cardinality attacks exceeding {@code maxTrackedKeys},
 *       expired entries are pruned first and oldest entries are evicted to
 *       guarantee bounded memory (which could reset older buckets).</li>
 * </ul>
 * For multi-instance production deployments, replace with a distributed store
 * (e.g., Redis with Bucket4j/Lua or an API gateway/WAF rate limiter).
 */
@Component
public class InMemoryRateLimiter {

    public static final int DEFAULT_MAX_TRACKED_KEYS = 10_000;

    private final Clock clock;
    private final int maxTrackedKeys;
    private final ConcurrentHashMap<String, AttemptWindow> buckets = new ConcurrentHashMap<>();
    private final Object evictionLock = new Object();

    @Autowired
    public InMemoryRateLimiter() {
        this(Clock.systemUTC(), DEFAULT_MAX_TRACKED_KEYS);
    }

    public InMemoryRateLimiter(Clock clock, int maxTrackedKeys) {
        if (maxTrackedKeys < 1) {
            throw new IllegalArgumentException("maxTrackedKeys must be at least 1");
        }
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.maxTrackedKeys = maxTrackedKeys;
    }

    public void checkAllowed(String key, SecurityProperties.RateLimit policy, String message) {
        if (!policy.isEnabled()) {
            return;
        }
        Instant now = clock.instant();
        AttemptWindow existing = buckets.get(key);
        if (existing == null) {
            return;
        }
        if (existing.isFullyExpired(now)) {
            buckets.remove(key, existing);
            return;
        }
        long retryAfter = existing.retryAfterSeconds(now);
        if (retryAfter > 0) {
            throw new TooManyRequestsException(message, retryAfter);
        }
    }

    public void recordFailure(String key, SecurityProperties.RateLimit policy) {
        if (!policy.isEnabled()) {
            return;
        }
        Instant now = clock.instant();
        ensureCapacityForKey(key, now);
        buckets.compute(key, (k, current) -> {
            if (current == null || current.isWindowExpired(now)) {
                Instant windowExpiresAt = now.plusSeconds(policy.getWindowSeconds());
                if (1 >= policy.getMaxAttempts()) {
                    Instant lockedUntil = now.plusSeconds(policy.getLockoutSeconds());
                    return new AttemptWindow(now, 1, lockedUntil, maxInstant(windowExpiresAt, lockedUntil));
                }
                return new AttemptWindow(now, 1, null, windowExpiresAt);
            }
            if (current.isLocked(now)) {
                return current;
            }
            int nextCount = current.attempts() + 1;
            Instant lockedUntil = nextCount >= policy.getMaxAttempts()
                ? now.plusSeconds(policy.getLockoutSeconds())
                : null;
            Instant expiresAt = lockedUntil != null
                ? maxInstant(current.expiresAt(), lockedUntil)
                : current.expiresAt();
            return new AttemptWindow(current.windowStart(), nextCount, lockedUntil, expiresAt);
        });
    }

    public void checkAndConsume(String key, SecurityProperties.RateLimit policy, String message) {
        if (!policy.isEnabled()) {
            return;
        }
        Instant now = clock.instant();
        ensureCapacityForKey(key, now);
        AttemptWindow updated = buckets.compute(key, (k, current) -> {
            if (current == null || current.isWindowExpired(now)) {
                Instant windowExpiresAt = now.plusSeconds(policy.getWindowSeconds());
                return new AttemptWindow(now, 1, null, windowExpiresAt);
            }
            if (current.isLocked(now)) {
                return current;
            }
            int nextCount = current.attempts() + 1;
            if (nextCount > policy.getMaxAttempts()) {
                Instant lockedUntil = now.plusSeconds(policy.getLockoutSeconds());
                return new AttemptWindow(
                    current.windowStart(),
                    nextCount,
                    lockedUntil,
                    maxInstant(current.expiresAt(), lockedUntil)
                );
            }
            return new AttemptWindow(current.windowStart(), nextCount, null, current.expiresAt());
        });
        long retryAfter = updated.retryAfterSeconds(now);
        if (retryAfter > 0) {
            throw new TooManyRequestsException(message, retryAfter);
        }
    }

    public void reset(String key) {
        buckets.remove(key);
    }

    public void clearAll() {
        buckets.clear();
    }

    public int trackedKeyCount() {
        return buckets.size();
    }

    private void ensureCapacityForKey(String key, Instant now) {
        if (buckets.containsKey(key) || buckets.size() < maxTrackedKeys) {
            return;
        }
        synchronized (evictionLock) {
            if (buckets.containsKey(key) || buckets.size() < maxTrackedKeys) {
                return;
            }
            pruneExpired(now);
            if (buckets.size() >= maxTrackedKeys) {
                int toEvict = (buckets.size() - maxTrackedKeys) + 1;
                evictOldest(now, toEvict);
            }
        }
    }

    private void pruneExpired(Instant now) {
        Iterator<Map.Entry<String, AttemptWindow>> it = buckets.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, AttemptWindow> entry = it.next();
            AttemptWindow window = entry.getValue();
            if (window.isFullyExpired(now)) {
                buckets.remove(entry.getKey(), window);
            }
        }
    }

    private void evictOldest(Instant now, int count) {
        // Prefer evicting non-locked entries first, then earliest windowStart.
        List<Map.Entry<String, AttemptWindow>> candidates = buckets.entrySet().stream()
            .sorted(Comparator
                .comparing((Map.Entry<String, AttemptWindow> e) -> e.getValue().isLocked(now))
                .thenComparing(e -> e.getValue().windowStart())
                .thenComparing(e -> e.getValue().expiresAt()))
            .limit(count)
            .toList();
        for (Map.Entry<String, AttemptWindow> entry : candidates) {
            buckets.remove(entry.getKey(), entry.getValue());
        }
    }

    private static Instant maxInstant(Instant a, Instant b) {
        return a.isAfter(b) ? a : b;
    }

    private record AttemptWindow(Instant windowStart, int attempts, Instant lockedUntil, Instant expiresAt) {
        boolean isLocked(Instant now) {
            return lockedUntil != null && now.isBefore(lockedUntil);
        }

        boolean isWindowExpired(Instant now) {
            return !isLocked(now) && !now.isBefore(expiresAt);
        }

        boolean isFullyExpired(Instant now) {
            return !isLocked(now) && !now.isBefore(expiresAt);
        }

        long retryAfterSeconds(Instant now) {
            if (!isLocked(now)) {
                return 0L;
            }
            long millis = lockedUntil.toEpochMilli() - now.toEpochMilli();
            return Math.max(1L, (millis + 999L) / 1000L);
        }
    }
}
