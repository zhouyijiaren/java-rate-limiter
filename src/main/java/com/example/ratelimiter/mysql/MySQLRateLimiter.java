package com.example.ratelimiter.mysql;

import com.example.ratelimiter.RateLimiter;
import com.example.ratelimiter.config.RateLimiterConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;

/**
 * MySQL-based implementation of a rate limiter using a fixed window approach.
 */
public class MySQLRateLimiter implements RateLimiter {
    private final HikariDataSource dataSource;
    private final String tableName;
    private boolean tableInitialized = false;

    private int maxRequests;
    private int windowSizeInSeconds;

    /**
     * Constructor for MySQLRateLimiter.
     *
     * @param dataSource HikariCP data source for database connections
     * @param tableName Table name for rate limiter data
     * @param config The initial configuration
     */
    public MySQLRateLimiter(HikariDataSource dataSource, String tableName, RateLimiterConfig config) {
        this.dataSource = dataSource;
        this.tableName = tableName;
        updateConfig(config);
        initializeTable();
    }

    /**
     * Initialize the rate limiter table if it doesn't exist.
     */
    private void initializeTable() {
        if (tableInitialized) {
            return;
        }

        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            
            String createTableSQL = String.format(
                "CREATE TABLE IF NOT EXISTS %s (" +
                "id VARCHAR(255) PRIMARY KEY, " +
                "key_name VARCHAR(255) NOT NULL, " +
                "window_start BIGINT NOT NULL, " +
                "count INT NOT NULL, " +
                "expire_at TIMESTAMP NOT NULL, " +
                "INDEX idx_expire_at (expire_at)" +
                ")", tableName);
            
            stmt.execute(createTableSQL);
            
            stmt.execute("SET GLOBAL event_scheduler = ON");
            
            try {
                stmt.execute(String.format("DROP EVENT IF EXISTS %s_cleanup", tableName));
            } catch (SQLException e) {
                // Ignore if event doesn't exist
            }
            
            String createEventSQL = String.format(
                "CREATE EVENT %s_cleanup " +
                "ON SCHEDULE EVERY 1 HOUR " +
                "DO " +
                "DELETE FROM %s WHERE expire_at < NOW()", 
                tableName, tableName);
            
            stmt.execute(createEventSQL);
            
            tableInitialized = true;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to initialize rate limiter table", e);
        }
    }

    @Override
    public void updateConfig(RateLimiterConfig newConfig) {
        this.maxRequests = newConfig.getCapacity().intValue();
        this.windowSizeInSeconds = newConfig.getWindowSizeInSeconds().intValue();
    }

    @Override
    public boolean isAllowed(String key, int permits) {
        long currentTimeSeconds = Instant.now().getEpochSecond();
        long windowStartSeconds = currentTimeSeconds - (currentTimeSeconds % windowSizeInSeconds);
        long windowEndSeconds = windowStartSeconds + windowSizeInSeconds;
        
        String windowId = key + ":" + windowStartSeconds;
        
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            
            try {
                String upsertSQL = String.format(
                    "INSERT INTO %s (id, key_name, window_start, count, expire_at) " +
                    "VALUES (?, ?, ?, ?, FROM_UNIXTIME(?)) " +
                    "ON DUPLICATE KEY UPDATE count = count + ?", 
                    tableName);
                
                try (PreparedStatement pstmt = conn.prepareStatement(upsertSQL)) {
                    pstmt.setString(1, windowId);
                    pstmt.setString(2, key);
                    pstmt.setLong(3, windowStartSeconds);
                    pstmt.setInt(4, permits);
                    pstmt.setLong(5, windowEndSeconds);
                    pstmt.setInt(6, permits);
                    pstmt.executeUpdate();
                }
                
                String selectSQL = String.format(
                    "SELECT count FROM %s WHERE id = ?", 
                    tableName);
                
                try (PreparedStatement pstmt = conn.prepareStatement(selectSQL)) {
                    pstmt.setString(1, windowId);
                    try (ResultSet rs = pstmt.executeQuery()) {
                        if (rs.next()) {
                            int count = rs.getInt("count");
                            boolean allowed = count <= maxRequests;
                            
                            if (!allowed) {
                                conn.rollback();
                            } else {
                                conn.commit();
                            }
                            
                            return allowed;
                        }
                    }
                }
                
                conn.rollback();
                return false;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to check rate limit", e);
        }
    }

    @Override
    public void reset(String key) {
        long currentTimeSeconds = Instant.now().getEpochSecond();
        long windowStartSeconds = currentTimeSeconds - (currentTimeSeconds % windowSizeInSeconds);
        
        String windowId = key + ":" + windowStartSeconds;
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(
                 String.format("DELETE FROM %s WHERE id = ?", tableName))) {
            
            pstmt.setString(1, windowId);
            pstmt.executeUpdate();
            
        } catch (SQLException e) {
            throw new RuntimeException("Failed to reset rate limit", e);
        }
    }
}
