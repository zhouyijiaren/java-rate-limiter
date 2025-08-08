package com.example.ratelimiter;

import com.example.ratelimiter.config.ConfigHttpServer;
import com.example.ratelimiter.config.ConfigManager;
import com.example.ratelimiter.config.RateLimiterConfig;
import com.example.ratelimiter.config.RateLimiterType;
import com.example.ratelimiter.embedded.EmbeddedDatabaseManager;

import java.io.IOException;
import java.sql.SQLException;

/**
 * Example class demonstrating usage of the dynamically configurable rate limiter.
 */
public class RateLimiterExample {

    public static void main(String[] args) {
        ConfigHttpServer configServer = null;
        try {
            // Start embedded databases for the examples
            EmbeddedDatabaseManager.start();

            // Start the configuration server on port 8080
            configServer = new ConfigHttpServer(8080);
            configServer.start();

            // Run the dynamic Guava rate limiter example
            dynamicGuavaExample();

        } catch (IOException | SQLException | InterruptedException e) {
            System.err.println("An error occurred: " + e.getMessage());
            e.printStackTrace();
        } finally {
            // Stop the servers
            if (configServer != null) {
                configServer.stop();
            }
            EmbeddedDatabaseManager.stop();
        }
    }

    /**
     * Demonstrates the dynamic configuration of a Guava-based rate limiter.
     */
    private static void dynamicGuavaExample() throws InterruptedException {
        System.out.println("\n===== Dynamic Guava Rate Limiter Example =====");
        
        // --- Initial Configuration ---
        String limiterId = "guava-limiter-1";
        RateLimiterConfig initialConfig = new RateLimiterConfig();
        initialConfig.setType(RateLimiterType.GUAVA);
        initialConfig.setPermitsPerSecond(2.0); // 2 permits per second
        initialConfig.setExpirationTimeInMinutes(10L);

        // Register the initial configuration
        ConfigManager.getInstance().registerConfig(limiterId, initialConfig);
        
        // Get the rate limiter from the factory
        RateLimiter rateLimiter = RateLimiterFactory.getInstance().getOrCreate(limiterId);

        System.out.println("\n--- Testing with initial configuration (2 permits/sec) ---");
        runTestLoop(rateLimiter, "user-a", 5, 200);

        // --- Dynamic Update ---
        System.out.println("\n--- Dynamically updating configuration to 5 permits/sec ---");
        System.out.println("You can also do this via curl:");
        System.out.println("curl -X POST http://localhost:8080/config/" + limiterId + " -d '{\"permitsPerSecond\":5.0}'");
        
        RateLimiterConfig updatedConfig = new RateLimiterConfig();
        updatedConfig.setType(RateLimiterType.GUAVA);
        updatedConfig.setPermitsPerSecond(5.0); // 5 permits per second
        updatedConfig.setExpirationTimeInMinutes(10L);

        // Simulate an API call by updating the config manager
        ConfigManager.getInstance().updateConfig(limiterId, updatedConfig);
        
        // Give the listener a moment to process (in a real app, this might be async)
        Thread.sleep(100);

        System.out.println("\n--- Testing with updated configuration (5 permits/sec) ---");
        runTestLoop(rateLimiter, "user-b", 10, 200);
        
        System.out.println("\nExample finished.");
    }

    /**
     * Helper method to run a loop of requests against a rate limiter.
     *
     * @param rateLimiter The rate limiter to test
     * @param userId The user ID to test with
     * @param requests The number of requests to make
     * @param delayMs The delay between requests in milliseconds
     */
    private static void runTestLoop(RateLimiter rateLimiter, String userId, int requests, int delayMs) throws InterruptedException {
        int allowedCount = 0;
        for (int i = 0; i < requests; i++) {
            boolean allowed = rateLimiter.isAllowed(userId);
            if (allowed) {
                allowedCount++;
            }
            System.out.println("Request " + (i + 1) + " for " + userId + ": " + (allowed ? "Allowed" : "Denied"));
            Thread.sleep(delayMs);
        }
        System.out.println("Result: " + allowedCount + " out of " + requests + " requests were allowed.");
    }
}
