package com.example.ratelimiter.config;

import java.util.Objects;

/**
 * Data class for rate limiter configuration.
 * Using wrapper types to allow for null values if a parameter is not applicable.
 */
public class RateLimiterConfig {

    private RateLimiterType type;
    private Double permitsPerSecond;
    private Long capacity;
    private Long refillRate;
    private Long windowSizeInSeconds;
    private Long expirationTimeInMinutes;

    // Getters and setters

    public RateLimiterType getType() {
        return type;
    }

    public void setType(RateLimiterType type) {
        this.type = type;
    }

    public Double getPermitsPerSecond() {
        return permitsPerSecond;
    }

    public void setPermitsPerSecond(Double permitsPerSecond) {
        this.permitsPerSecond = permitsPerSecond;
    }

    public Long getCapacity() {
        return capacity;
    }

    public void setCapacity(Long capacity) {
        this.capacity = capacity;
    }

    public Long getRefillRate() {
        return refillRate;
    }

    public void setRefillRate(Long refillRate) {
        this.refillRate = refillRate;
    }

    public Long getWindowSizeInSeconds() {
        return windowSizeInSeconds;
    }

    public void setWindowSizeInSeconds(Long windowSizeInSeconds) {
        this.windowSizeInSeconds = windowSizeInSeconds;
    }

    public Long getExpirationTimeInMinutes() {
        return expirationTimeInMinutes;
    }

    public void setExpirationTimeInMinutes(Long expirationTimeInMinutes) {
        this.expirationTimeInMinutes = expirationTimeInMinutes;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RateLimiterConfig that = (RateLimiterConfig) o;
        return type == that.type &&
                Objects.equals(permitsPerSecond, that.permitsPerSecond) &&
                Objects.equals(capacity, that.capacity) &&
                Objects.equals(refillRate, that.refillRate) &&
                Objects.equals(windowSizeInSeconds, that.windowSizeInSeconds) &&
                Objects.equals(expirationTimeInMinutes, that.expirationTimeInMinutes);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, permitsPerSecond, capacity, refillRate, windowSizeInSeconds, expirationTimeInMinutes);
    }
}
