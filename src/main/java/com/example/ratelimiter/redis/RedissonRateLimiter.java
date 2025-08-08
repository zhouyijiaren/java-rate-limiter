package com.example.ratelimiter.redis;

import com.example.ratelimiter.RateLimiter;
import com.example.ratelimiter.config.RateLimiterConfig;
import org.redisson.api.RRateLimiter;
import org.redisson.api.RateIntervalUnit;
import org.redisson.api.RedissonClient;

/**
 * Redisson-based implementation of a rate limiter.
 */
public class RedissonRateLimiter implements RateLimiter {
    private final RedissonClient redissonClient;
    private final String keyPrefix;
    private RRateLimiter rateLimiter;

    private long rate;
    private long rateInterval;
    private RateIntervalUnit rateIntervalUnit;

    /**
     * Constructor for RedissonRateLimiter.
     *
     * @param redissonClient Redisson client instance
     * @param config The initial configuration
     * @param keyPrefix Prefix for the rate limiter key
     */
    public RedissonRateLimiter(RedissonClient redissonClient, RateLimiterConfig config, String keyPrefix) {
        this.redissonClient = redissonClient;
        this.keyPrefix = keyPrefix;
        this.rateLimiter = redissonClient.getRateLimiter(keyPrefix);
        updateConfig(config);
    }

    @Override
    public void updateConfig(RateLimiterConfig newConfig) {
        this.rate = newConfig.getCapacity(); // Using capacity for rate
        this.rateInterval = newConfig.getWindowSizeInSeconds(); // Using window for interval
        this.rateIntervalUnit = RateIntervalUnit.SECONDS; // Assuming seconds

        // Update the rate limiter settings
        this.rateLimiter.trySetRate(org.redisson.api.RateType.OVERALL, this.rate, this.rateInterval, this.rateIntervalUnit);
    }

    @Override
    public boolean isAllowed(String key, int permits) {
        // Note: Redisson's RRateLimiter is often used for global or sharded rate limiting,
        // so the 'key' parameter might be ignored if the limiter is configured for a single resource.
        // For distinct keys, one would typically get a new RRateLimiter instance per key.
        // Here, we use one RRateLimiter for the entire prefix.
        return rateLimiter.tryAcquire(permits);
    }

    @Override
    public void reset(String key) {
        // Deletes the rate limiter completely
        rateLimiter.delete();
        // Re-initialize with the last known config
        this.rateLimiter = redissonClient.getRateLimiter(keyPrefix);
        this.rateLimiter.trySetRate(org.redisson.api.RateType.OVERALL, this.rate, this.rateInterval, this.rateIntervalUnit);
    }
}
