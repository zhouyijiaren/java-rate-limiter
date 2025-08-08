package com.example.ratelimiter.config;

/**
 * Enum representing the different types of rate limiter implementations.
 */
public enum RateLimiterType {
    GUAVA,
    REDIS_TOKEN_BUCKET,
    REDIS_SLIDING_WINDOW,
    REDISSON,
    MYSQL
}
