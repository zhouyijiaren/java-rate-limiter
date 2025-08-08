package com.example.ratelimiter.inmemory;

import com.example.ratelimiter.RateLimiter;
import com.example.ratelimiter.config.RateLimiterConfig;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;

import java.util.concurrent.TimeUnit;

/**
 * In-memory rate limiter implementation using Google Guava's RateLimiter.
 * Note: This implementation is suitable for single-node applications only.
 */
public class GuavaRateLimiter implements RateLimiter {
    private double permitsPerSecond;
    private final Cache<String, com.google.common.util.concurrent.RateLimiter> limiters;

    /**
     * Constructor for GuavaRateLimiter.
     *
     * @param config The initial configuration for the rate limiter.
     */
    public GuavaRateLimiter(RateLimiterConfig config) {
        this.permitsPerSecond = config.getPermitsPerSecond();
        this.limiters = CacheBuilder.newBuilder()
                .expireAfterAccess(config.getExpirationTimeInMinutes(), TimeUnit.MINUTES)
                .build();
    }

    @Override
    public void updateConfig(RateLimiterConfig newConfig) {
        this.permitsPerSecond = newConfig.getPermitsPerSecond();

        // Update the rate for all existing limiters in the cache
        limiters.asMap().forEach((key, limiter) -> limiter.setRate(this.permitsPerSecond));
    }

    @Override
    public boolean isAllowed(String key, int permits) {
        com.google.common.util.concurrent.RateLimiter limiter = getLimiter(key);
        return limiter.tryAcquire(permits);
    }

    @Override
    public void reset(String key) {
        limiters.invalidate(key);
    }

    /**
     * Get or create a rate limiter for the given key.
     *
     * @param key The key to get the rate limiter for
     * @return A Guava RateLimiter instance
     */
    private com.google.common.util.concurrent.RateLimiter getLimiter(String key) {
        com.google.common.util.concurrent.RateLimiter limiter = limiters.getIfPresent(key);
        if (limiter == null) {
            limiter = com.google.common.util.concurrent.RateLimiter.create(permitsPerSecond);
            limiters.put(key, limiter);
        }
        return limiter;
    }
}
