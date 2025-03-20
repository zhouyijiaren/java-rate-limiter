package com.example.ratelimiter.redis;

import com.example.ratelimiter.RateLimiter;
import org.redisson.api.RRateLimiter;
import org.redisson.api.RateIntervalUnit;
import org.redisson.api.RateType;
import org.redisson.api.RedissonClient;

/**
 * Rate limiter implementation using Redisson client.
 * Redisson provides a built-in RateLimiter implementation based on Redis.
 */
public class RedissonRateLimiter implements RateLimiter {
    private final RedissonClient redissonClient;
    private final int rate;
    private final int rateInterval;
    private final RateIntervalUnit rateIntervalUnit;
    private final String keyPrefix;

    /**
     * Constructor for RedissonRateLimiter.
     *
     * @param redissonClient Redisson client instance
     * @param rate Maximum number of permits per interval
     * @param rateInterval Time interval
     * @param rateIntervalUnit Time unit for the interval
     * @param keyPrefix Prefix for rate limiter keys
     */
    public RedissonRateLimiter(RedissonClient redissonClient, int rate, int rateInterval, 
                              RateIntervalUnit rateIntervalUnit, String keyPrefix) {
        this.redissonClient = redissonClient;
        this.rate = rate;
        this.rateInterval = rateInterval;
        this.rateIntervalUnit = rateIntervalUnit;
        this.keyPrefix = keyPrefix;
    }

    @Override
    public boolean isAllowed(String key, int permits) {
        String rateLimiterKey = keyPrefix + ":" + key;
        RRateLimiter rateLimiter = redissonClient.getRateLimiter(rateLimiterKey);
        
        // Try to initialize the rate limiter if it doesn't exist
        if (!rateLimiter.isExists()) {
            rateLimiter.trySetRate(RateType.OVERALL, rate, rateInterval, rateIntervalUnit);
        }
        
        // Try to acquire the requested number of permits
        return rateLimiter.tryAcquire(permits);
    }

    @Override
    public void reset(String key) {
        String rateLimiterKey = keyPrefix + ":" + key;
        RRateLimiter rateLimiter = redissonClient.getRateLimiter(rateLimiterKey);
        
        if (rateLimiter.isExists()) {
            rateLimiter.delete();
        }
    }
}
