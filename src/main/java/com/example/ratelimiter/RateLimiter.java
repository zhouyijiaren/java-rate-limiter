package com.example.ratelimiter;

/**
 * Interface for rate limiter implementations.
 * This interface defines the contract for different rate limiter implementations
 * using various database technologies.
 */
public interface RateLimiter {
    
    /**
     * Checks if a request is allowed based on the rate limiting rules.
     * 
     * @param key The identifier for the entity being rate limited (e.g., user ID, IP address)
     * @param permits The number of permits to acquire (default is 1)
     * @return true if the request is allowed, false if it exceeds the rate limit
     */
    boolean isAllowed(String key, int permits);
    
    /**
     * Simplified version that acquires a single permit.
     * 
     * @param key The identifier for the entity being rate limited
     * @return true if the request is allowed, false if it exceeds the rate limit
     */
    default boolean isAllowed(String key) {
        return isAllowed(key, 1);
    }
    
    /**
     * Resets the rate limiter for a specific key.
     * 
     * @param key The identifier to reset
     */
    void reset(String key);
}
