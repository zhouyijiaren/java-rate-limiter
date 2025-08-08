package com.example.ratelimiter.config;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Singleton manager for rate limiter configurations.
 * This class is thread-safe.
 */
public class ConfigManager {

    private static final ConfigManager INSTANCE = new ConfigManager();

    private final Map<String, RateLimiterConfig> configs = new ConcurrentHashMap<>();
    private Consumer<String> updateListener;

    private ConfigManager() {
        // Private constructor for singleton
    }

    public static ConfigManager getInstance() {
        return INSTANCE;
    }

    /**
     * Sets a listener to be notified of config updates.
     * The listener will receive the ID of the updated limiter.
     *
     * @param listener A consumer that accepts the updated limiter ID
     */
    public void setUpdateListener(Consumer<String> listener) {
        this.updateListener = listener;
    }

    /**
     * Gets the configuration for a given limiter ID.
     *
     * @param limiterId The ID of the limiter
     * @return The configuration, or null if not found
     */
    public RateLimiterConfig getConfig(String limiterId) {
        return configs.get(limiterId);
    }

    /**
     * Updates the configuration for a given limiter ID.
     * Notifies the listener if one is registered.
     *
     * @param limiterId The ID of the limiter to update
     * @param newConfig The new configuration
     */
    public void updateConfig(String limiterId, RateLimiterConfig newConfig) {
        configs.put(limiterId, newConfig);
        if (updateListener != null) {
            updateListener.accept(limiterId);
        }
    }

    /**
     * Registers a new configuration.
     * This is an alternative to updateConfig for clarity when adding a new config.
     *
     * @param limiterId The ID of the new limiter
     * @param config The configuration
     */
    public void registerConfig(String limiterId, RateLimiterConfig config) {
        configs.put(limiterId, config);
    }
}
