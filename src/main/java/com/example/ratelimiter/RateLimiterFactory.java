package com.example.ratelimiter;

import com.example.ratelimiter.config.ConfigManager;
import com.example.ratelimiter.config.RateLimiterConfig;
import com.example.ratelimiter.embedded.EmbeddedDatabaseManager;
import com.example.ratelimiter.inmemory.GuavaRateLimiter;
import com.example.ratelimiter.mysql.MySQLRateLimiter;
import com.example.ratelimiter.redis.RedisSlidingWindowRateLimiter;
import com.example.ratelimiter.redis.RedisTokenBucketRateLimiter;
import com.example.ratelimiter.redis.RedissonRateLimiter;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Factory for creating and managing RateLimiter instances.
 * This class is a singleton.
 */
public class RateLimiterFactory {

    private static final RateLimiterFactory INSTANCE = new RateLimiterFactory();

    private final Map<String, RateLimiter> limiterCache = new ConcurrentHashMap<>();
    private final ConfigManager configManager = ConfigManager.getInstance();

    private RateLimiterFactory() {
        // Register a listener to handle config updates
        configManager.setUpdateListener(this::handleConfigUpdate);
    }

    public static RateLimiterFactory getInstance() {
        return INSTANCE;
    }

    /**
     * Gets an existing RateLimiter or creates a new one based on the configuration.
     *
     * @param limiterId The ID of the limiter, as defined in the ConfigManager
     * @return The RateLimiter instance
     */
    public RateLimiter getOrCreate(String limiterId) {
        return limiterCache.computeIfAbsent(limiterId, this::createLimiter);
    }

    /**
     * Handles a configuration update notification from the ConfigManager.
     *
     * @param limiterId The ID of the limiter that was updated
     */
    private void handleConfigUpdate(String limiterId) {
        RateLimiter limiter = limiterCache.get(limiterId);
        if (limiter != null) {
            RateLimiterConfig newConfig = configManager.getConfig(limiterId);
            if (newConfig != null) {
                limiter.updateConfig(newConfig);
                System.out.println("Updated configuration for limiter: " + limiterId);
            }
        }
    }

    /**
     * Creates a new RateLimiter instance based on its configuration.
     *
     * @param limiterId The ID of the limiter to create
     * @return A new RateLimiter instance
     */
    private RateLimiter createLimiter(String limiterId) {
        RateLimiterConfig config = configManager.getConfig(limiterId);
        if (config == null) {
            throw new IllegalArgumentException("No configuration found for limiter ID: " + limiterId);
        }

        switch (config.getType()) {
            case GUAVA:
                return new GuavaRateLimiter(config);
            case REDIS_TOKEN_BUCKET:
                return new RedisTokenBucketRateLimiter(
                        EmbeddedDatabaseManager.getJedisPool(),
                        config,
                        "ratelimiter:token",
                        3600);
            case REDIS_SLIDING_WINDOW:
                return new RedisSlidingWindowRateLimiter(
                        EmbeddedDatabaseManager.getJedisPool(),
                        config,
                        "ratelimiter:sliding");
            case REDISSON:
                return new RedissonRateLimiter(
                        EmbeddedDatabaseManager.getRedissonClient(),
                        config,
                        "ratelimiter:redisson");
            case MYSQL:
                return new MySQLRateLimiter(
                        EmbeddedDatabaseManager.getH2DataSource(),
                        "rate_limits",
                        config);
            default:
                throw new IllegalArgumentException("Unsupported rate limiter type: " + config.getType());
        }
    }
}
