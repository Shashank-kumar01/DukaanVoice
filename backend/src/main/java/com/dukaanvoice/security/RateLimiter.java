package com.dukaanvoice.security;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Thread-safe in-memory Token Bucket rate limiter.
 * Provides per-key burst protection and continuous token replenishment.
 */
public class RateLimiter {

    private final long capacity;
    private final double refillTokensPerSecond;
    private final ConcurrentMap<String, BucketState> buckets = new ConcurrentHashMap<>();

    public RateLimiter(long capacity, double refillTokensPerSecond) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be strictly positive.");
        }
        if (refillTokensPerSecond <= 0) {
            throw new IllegalArgumentException("Refill rate must be strictly positive.");
        }
        this.capacity = capacity;
        this.refillTokensPerSecond = refillTokensPerSecond;
    }

    public static class BucketState {
        private final double tokens;
        private final long lastRefillTimeMs;
        private final boolean allowed;

        public BucketState(double tokens, long lastRefillTimeMs, boolean allowed) {
            this.tokens = tokens;
            this.lastRefillTimeMs = lastRefillTimeMs;
            this.allowed = allowed;
        }

        public double getTokens() {
            return tokens;
        }

        public long getLastRefillTimeMs() {
            return lastRefillTimeMs;
        }

        public boolean isAllowed() {
            return allowed;
        }
    }

    /**
     * Attempts to acquire 1 token for the specified key using system clock.
     */
    public boolean tryAcquire(String key) {
        return tryAcquire(key, System.currentTimeMillis());
    }

    /**
     * Attempts to acquire 1 token for the specified key with an explicit timestamp.
     * Useful for deterministic unit testing.
     */
    public boolean tryAcquire(String key, long nowMs) {
        if (key == null) {
            return false;
        }
        BucketState result = buckets.compute(key, (k, existing) -> {
            if (existing == null) {
                // First request: consume 1 token from full capacity
                return new BucketState(capacity - 1.0, nowMs, true);
            }

            double elapsedSeconds = Math.max(0, (nowMs - existing.lastRefillTimeMs) / 1000.0);
            double currentTokens = Math.min(capacity, existing.tokens + (elapsedSeconds * refillTokensPerSecond));

            if (currentTokens >= 1.0) {
                return new BucketState(currentTokens - 1.0, nowMs, true);
            } else {
                return new BucketState(currentTokens, existing.lastRefillTimeMs, false);
            }
        });
        return result.allowed;
    }

    /**
     * Returns the remaining tokens for a key without consuming, or capacity if key does not exist.
     */
    public double getRemainingTokens(String key) {
        return getRemainingTokens(key, System.currentTimeMillis());
    }

    public double getRemainingTokens(String key, long nowMs) {
        BucketState state = buckets.get(key);
        if (state == null) {
            return capacity;
        }
        double elapsedSeconds = Math.max(0, (nowMs - state.lastRefillTimeMs) / 1000.0);
        return Math.min(capacity, state.tokens + (elapsedSeconds * refillTokensPerSecond));
    }

    /**
     * Resets all buckets (used in test cleanups).
     */
    public void reset() {
        buckets.clear();
    }

    /**
     * Removes buckets that have been idle longer than maxIdleTimeMs and are fully refilled.
     */
    public void cleanup(long maxIdleTimeMs) {
        long now = System.currentTimeMillis();
        buckets.entrySet().removeIf(entry ->
                (now - entry.getValue().lastRefillTimeMs) > maxIdleTimeMs &&
                entry.getValue().tokens >= (capacity - 1.0)
        );
    }

    public long getCapacity() {
        return capacity;
    }

    public double getRefillTokensPerSecond() {
        return refillTokensPerSecond;
    }
}
