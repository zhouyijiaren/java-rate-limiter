package com.example.ratelimiter.redis;

import com.example.ratelimiter.RateLimiter;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.params.SetParams;

import java.time.Instant;

/**
 * Redis-based implementation of the Token Bucket rate limiting algorithm.
 * Uses Redis to store the token count and last refresh time.
 */
public class RedisTokenBucketRateLimiter implements RateLimiter {
    private final JedisPool jedisPool;
    private final int capacity;
    private final int refillRate;  // tokens per second
    private final int refillTimeInSeconds;
    private final String keyPrefix;
    private final int expiryTimeInSeconds;

    /**
     * Constructor for RedisTokenBucketRateLimiter.
     *
     * @param jedisPool Redis connection pool
     * @param capacity Maximum number of tokens in the bucket
     * @param refillRate Rate at which tokens are refilled (tokens per second)
     * @param keyPrefix Prefix for Redis keys to avoid collisions
     * @param expiryTimeInSeconds TTL for Redis keys to avoid memory leaks
     */
    public RedisTokenBucketRateLimiter(JedisPool jedisPool, int capacity, int refillRate, 
                                       String keyPrefix, int expiryTimeInSeconds) {
        this.jedisPool = jedisPool;
        this.capacity = capacity;
        this.refillRate = refillRate;
        this.refillTimeInSeconds = 1; // 1 second per refill cycle
        this.keyPrefix = keyPrefix;
        this.expiryTimeInSeconds = expiryTimeInSeconds;
    }

    @Override
    public boolean isAllowed(String key, int permits) {
        String bucketKey = keyPrefix + ":" + key + ":bucket";
        String timestampKey = keyPrefix + ":" + key + ":ts";
        
        try (Jedis jedis = jedisPool.getResource()) {
            // Use a Lua script to ensure atomicity
            String luaScript = 
                "local bucket_key = KEYS[1] " +
                "local timestamp_key = KEYS[2] " +
                "local capacity = tonumber(ARGV[1]) " +
                "local permits = tonumber(ARGV[2]) " +
                "local refill_rate = tonumber(ARGV[3]) " +
                "local refill_time = tonumber(ARGV[4]) " +
                "local current_time = tonumber(ARGV[5]) " +
                "local ttl = tonumber(ARGV[6]) " +
                
                "local last_refresh = tonumber(redis.call('get', timestamp_key)) " +
                "if last_refresh == nil then " +
                "    last_refresh = 0 " +
                "end " +
                
                "local tokens = tonumber(redis.call('get', bucket_key)) " +
                "if tokens == nil then " +
                "    tokens = capacity " +
                "end " +
                
                "local elapsed_time = current_time - last_refresh " +
                "local tokens_to_add = math.floor(elapsed_time / refill_time) * refill_rate " +
                
                "if tokens_to_add > 0 then " +
                "    tokens = math.min(capacity, tokens + tokens_to_add) " +
                "    redis.call('set', timestamp_key, current_time, 'EX', ttl) " +
                "end " +
                
                "local allowed = 0 " +
                "if tokens >= permits then " +
                "    tokens = tokens - permits " +
                "    allowed = 1 " +
                "end " +
                
                "redis.call('set', bucket_key, tokens, 'EX', ttl) " +
                "return allowed";
            
            long currentTimeSeconds = Instant.now().getEpochSecond();
            
            Object result = jedis.eval(
                luaScript,
                2, // number of keys
                bucketKey, timestampKey, // keys
                String.valueOf(capacity),
                String.valueOf(permits),
                String.valueOf(refillRate),
                String.valueOf(refillTimeInSeconds),
                String.valueOf(currentTimeSeconds),
                String.valueOf(expiryTimeInSeconds) // arguments
            );
            
            return ((Long) result) == 1;
        }
    }

    @Override
    public void reset(String key) {
        String bucketKey = keyPrefix + ":" + key + ":bucket";
        String timestampKey = keyPrefix + ":" + key + ":ts";
        
        try (Jedis jedis = jedisPool.getResource()) {
            jedis.del(bucketKey, timestampKey);
        }
    }
}
