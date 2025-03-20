package com.example.ratelimiter;

import com.example.ratelimiter.embedded.EmbeddedDatabaseManager;
import com.example.ratelimiter.inmemory.GuavaRateLimiter;
import com.example.ratelimiter.redis.RedisTokenBucketRateLimiter;
import com.example.ratelimiter.redis.RedisSlidingWindowRateLimiter;
import com.example.ratelimiter.redis.RedissonRateLimiter;
import com.example.ratelimiter.mysql.MySQLRateLimiter;
import com.zaxxer.hikari.HikariDataSource;
import org.redisson.api.RateIntervalUnit;
import org.redisson.api.RedissonClient;
import redis.clients.jedis.JedisPool;

import java.io.IOException;
import java.sql.SQLException;

/**
 * Example class demonstrating usage of different rate limiter implementations.
 */
public class RateLimiterExample {

    public static void main(String[] args) {
        try {
            // Start embedded databases
            EmbeddedDatabaseManager.start();
            
            try {
                // Example usage of each rate limiter
                System.out.println("\n运行内存速率限制器示例...");
                exampleGuavaRateLimiter();
                
                System.out.println("\n运行Redis令牌桶速率限制器示例...");
                exampleRedisTokenBucketRateLimiter();
                
                System.out.println("\n运行Redis滑动窗口速率限制器示例...");
                exampleRedisSlidingWindowRateLimiter();
                
                System.out.println("\n运行Redisson速率限制器示例...");
                // exampleRedissonRateLimiter();
                
                System.out.println("\n运行H2数据库速率限制器示例...");
                exampleH2RateLimiter();
            } finally {
                // Stop embedded databases
                EmbeddedDatabaseManager.stop();
            }
        } catch (IOException | SQLException e) {
            System.err.println("启动嵌入式数据库时出错: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Example of using the in-memory Guava rate limiter.
     */
    private static void exampleGuavaRateLimiter() {
        System.out.println("===== Guava内存速率限制器示例 =====");
        
        // Create a rate limiter with 5 permits per second, expiring after 10 minutes of inactivity
        RateLimiter rateLimiter = new GuavaRateLimiter(5.0, 10);
        
        // Example user ID
        String userId = "user123";
        
        // Try to acquire permits
        for (int i = 0; i < 10; i++) {
            boolean allowed = rateLimiter.isAllowed(userId);
            System.out.println("请求 " + (i + 1) + " 是否允许: " + allowed);
            
            // Add a small delay between requests
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        
        // Reset the rate limiter for this user
        rateLimiter.reset(userId);
        System.out.println("已重置用户速率限制: " + userId);
        
        // Try again after reset
        boolean allowed = rateLimiter.isAllowed(userId);
        System.out.println("重置后的请求是否允许: " + allowed);
    }

    /**
     * Example of using the Redis Token Bucket rate limiter.
     */
    private static void exampleRedisTokenBucketRateLimiter() {
        System.out.println("===== Redis令牌桶速率限制器示例 =====");
        
        // Get the Jedis pool from the embedded database manager
        JedisPool jedisPool = EmbeddedDatabaseManager.getJedisPool();
        
        // Create a rate limiter with 10 tokens capacity, refilling at 1 token per second
        RateLimiter rateLimiter = new RedisTokenBucketRateLimiter(
            jedisPool, 10, 1, "ratelimiter:token", 3600);
        
        // Example user ID
        String userId = "user123";
        
        // Try to acquire permits
        for (int i = 0; i < 15; i++) {
            boolean allowed = rateLimiter.isAllowed(userId);
            System.out.println("请求 " + (i + 1) + " 是否允许: " + allowed);
            
            // Add a small delay between requests
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        
        // Reset the rate limiter for this user
        rateLimiter.reset(userId);
        System.out.println("已重置用户速率限制: " + userId);
    }

    /**
     * Example of using the Redis Sliding Window rate limiter.
     */
    private static void exampleRedisSlidingWindowRateLimiter() {
        System.out.println("===== Redis滑动窗口速率限制器示例 =====");
        
        // Get the Jedis pool from the embedded database manager
        JedisPool jedisPool = EmbeddedDatabaseManager.getJedisPool();
        
        // Create a rate limiter with 5 requests per 10-second window
        RateLimiter rateLimiter = new RedisSlidingWindowRateLimiter(
            jedisPool, 5, 10, "ratelimiter:sliding");
        
        // Example user ID
        String userId = "user123";
        
        // Try to acquire permits
        for (int i = 0; i < 8; i++) {
            boolean allowed = rateLimiter.isAllowed(userId);
            System.out.println("请求 " + (i + 1) + " 是否允许: " + allowed);
            
            // Add a small delay between requests
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        
        // Reset the rate limiter for this user
        rateLimiter.reset(userId);
        System.out.println("已重置用户速率限制: " + userId);
    }

    /**
     * Example of using the Redisson rate limiter.
     */
    private static void exampleRedissonRateLimiter() {
        System.out.println("===== Redisson速率限制器示例 =====");
        
        // Get the Redisson client from the embedded database manager
        RedissonClient redissonClient = EmbeddedDatabaseManager.getRedissonClient();
        
        // Create a rate limiter with 10 permits per minute
        RateLimiter rateLimiter = new RedissonRateLimiter(
            redissonClient, 10, 1, RateIntervalUnit.MINUTES, "ratelimiter:redisson");
        
        // Example user ID
        String userId = "user123";
        
        // Try to acquire permits
        for (int i = 0; i < 15; i++) {
            boolean allowed = rateLimiter.isAllowed(userId);
            System.out.println("请求 " + (i + 1) + " 是否允许: " + allowed);
            
            // Add a small delay between requests
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        
        // Reset the rate limiter for this user
        rateLimiter.reset(userId);
        System.out.println("已重置用户速率限制: " + userId);
    }



    /**
     * Example of using the H2 database rate limiter.
     */
    private static void exampleH2RateLimiter() {
        System.out.println("===== H2数据库速率限制器示例 =====");
        
        // Get the H2 data source from the embedded database manager
        HikariDataSource dataSource = EmbeddedDatabaseManager.getH2DataSource();
        
        // Create a rate limiter with 10 requests per 60-second window
        RateLimiter rateLimiter = new MySQLRateLimiter(
            dataSource, "rate_limits", 10, 60);
        
        // Example user ID
        String userId = "user123";
        
        // Try to acquire permits
        for (int i = 0; i < 15; i++) {
            boolean allowed = rateLimiter.isAllowed(userId);
            System.out.println("请求 " + (i + 1) + " 是否允许: " + allowed);
            
            // Add a small delay between requests
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        
        // Reset the rate limiter for this user
        rateLimiter.reset(userId);
        System.out.println("已重置用户速率限制: " + userId);
    }
}
