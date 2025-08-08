package com.example.ratelimiter.redis;

import com.example.ratelimiter.RateLimiter;
import com.example.ratelimiter.config.RateLimiterConfig;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.Pipeline;
import redis.clients.jedis.Response;

import java.time.Instant;

/**
 * Redis-based implementation of the Sliding Window rate limiting algorithm.
 */
public class RedisSlidingWindowRateLimiter implements RateLimiter {
    private final JedisPool jedisPool;
    private final String keyPrefix;

    private long maxRequests;
    private long windowSizeInSeconds;

    /**
     * Constructor for RedisSlidingWindowRateLimiter.
     *
     * @param jedisPool Redis connection pool
     * @param config The initial configuration
     * @param keyPrefix Prefix for Redis keys to avoid collisions
     */
    public RedisSlidingWindowRateLimiter(JedisPool jedisPool, RateLimiterConfig config, String keyPrefix) {
        this.jedisPool = jedisPool;
        this.keyPrefix = keyPrefix;
        updateConfig(config);
    }

    @Override
    public void updateConfig(RateLimiterConfig newConfig) {
        this.maxRequests = newConfig.getCapacity(); // Using capacity for max requests
        this.windowSizeInSeconds = newConfig.getWindowSizeInSeconds();
    }

    @Override
    public boolean isAllowed(String key, int permits) {
        String redisKey = keyPrefix + ":" + key;
        long currentTimeMillis = Instant.now().toEpochMilli();
        
        try (Jedis jedis = jedisPool.getResource()) {
            Pipeline pipeline = jedis.pipelined();

            // Remove timestamps outside the window
            long windowStartMillis = currentTimeMillis - (windowSizeInSeconds * 1000);
            pipeline.zremrangeByScore(redisKey, 0, windowStartMillis);

            // Add the new request timestamp
            pipeline.zadd(redisKey, currentTimeMillis, String.valueOf(currentTimeMillis));

            // Get the current count of requests in the window
            Response<Long> count = pipeline.zcard(redisKey);

            // Set an expiration for the key to avoid memory leaks
            pipeline.expire(redisKey, (int) windowSizeInSeconds);
            
            // Execute the pipeline
            pipeline.sync();
            
            // Check if the count exceeds the max requests
            return count.get() <= maxRequests;
        }
    }

    @Override
    public void reset(String key) {
        String redisKey = keyPrefix + ":" + key;
        try (Jedis jedis = jedisPool.getResource()) {
            jedis.del(redisKey);
        }
    }
}
