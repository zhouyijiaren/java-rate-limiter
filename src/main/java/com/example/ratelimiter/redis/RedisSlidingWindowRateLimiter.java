package com.example.ratelimiter.redis;

import com.example.ratelimiter.RateLimiter;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;

import java.time.Instant;

/**
 * Redis-based implementation of the Sliding Window rate limiting algorithm.
 * Uses Redis sorted sets to track requests within a time window.
 */
public class RedisSlidingWindowRateLimiter implements RateLimiter {
    private final JedisPool jedisPool;
    private final int maxRequests;
    private final int windowSizeInSeconds;
    private final String keyPrefix;

    /**
     * Constructor for RedisSlidingWindowRateLimiter.
     *
     * @param jedisPool Redis connection pool
     * @param maxRequests Maximum number of requests allowed in the window
     * @param windowSizeInSeconds Size of the sliding window in seconds
     * @param keyPrefix Prefix for Redis keys to avoid collisions
     */
    public RedisSlidingWindowRateLimiter(JedisPool jedisPool, int maxRequests, 
                                         int windowSizeInSeconds, String keyPrefix) {
        this.jedisPool = jedisPool;
        this.maxRequests = maxRequests;
        this.windowSizeInSeconds = windowSizeInSeconds;
        this.keyPrefix = keyPrefix;
    }

    @Override
    public boolean isAllowed(String key, int permits) {
        String redisKey = keyPrefix + ":" + key;
        long currentTimeMillis = Instant.now().toEpochMilli();
        long windowStartMillis = currentTimeMillis - (windowSizeInSeconds * 1000);
        
        try (Jedis jedis = jedisPool.getResource()) {
            // Use a Lua script to ensure atomicity
            String luaScript = 
                "local key = KEYS[1] " +
                "local window_start_millis = tonumber(ARGV[1]) " +
                "local current_time_millis = tonumber(ARGV[2]) " +
                "local max_requests = tonumber(ARGV[3]) " +
                "local permits = tonumber(ARGV[4]) " +
                "local window_size_seconds = tonumber(ARGV[5]) " +
                
                // Remove old entries outside the current window
                "redis.call('ZREMRANGEBYSCORE', key, 0, window_start_millis) " +
                
                // Count current requests in the window
                "local current_requests = redis.call('ZCARD', key) " +
                
                "local allowed = 0 " +
                "if (current_requests + permits) <= max_requests then " +
                "    for i = 1, permits do " +
                "        redis.call('ZADD', key, current_time_millis + i, current_time_millis .. '-' .. i) " +
                "    end " +
                "    allowed = 1 " +
                "end " +
                
                // Set expiry on the key to save memory
                "redis.call('EXPIRE', key, window_size_seconds) " +
                "return allowed";
            
            Object result = jedis.eval(
                luaScript,
                1, // number of keys
                redisKey, // key
                String.valueOf(windowStartMillis),
                String.valueOf(currentTimeMillis),
                String.valueOf(maxRequests),
                String.valueOf(permits),
                String.valueOf(windowSizeInSeconds) // arguments
            );
            
            return ((Long) result) == 1;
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
