package com.example.ratelimiter.embedded;

import com.github.fppt.jedismock.RedisServer;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;

import java.io.IOException;
import java.net.ServerSocket;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Manager for embedded databases (Redis and H2) used for testing rate limiters.
 */
public class EmbeddedDatabaseManager {
    private static final int DEFAULT_REDIS_PORT = 6379;
    private static int REDIS_PORT = DEFAULT_REDIS_PORT;
    private static final String H2_DB_URL = "jdbc:h2:mem:ratelimiter;DB_CLOSE_DELAY=-1";
    private static final String H2_USERNAME = "sa";
    private static final String H2_PASSWORD = "";

    private static RedisServer redisServer;
    private static HikariDataSource h2DataSource;
    private static JedisPool jedisPool;
    private static RedissonClient redissonClient;
    private static final AtomicBoolean initialized = new AtomicBoolean(false);

    /**
     * Start embedded databases and initialize connection pools.
     * 
     * @throws IOException if Redis server fails to start
     * @throws SQLException if H2 database initialization fails
     */
    public static synchronized void start() throws IOException, SQLException {
        if (initialized.get()) {
            return;
        }

        // 首先检查是否有已经运行的Redis服务
        boolean existingRedisServer = false;
        try (redis.clients.jedis.Jedis jedis = new redis.clients.jedis.Jedis("localhost", DEFAULT_REDIS_PORT, 1000)) {
            String pong = jedis.ping();
            existingRedisServer = "PONG".equalsIgnoreCase(pong);
            if (existingRedisServer) {
                System.out.println("检测到现有Redis服务器在端口 " + DEFAULT_REDIS_PORT + "，将使用该服务器");
                REDIS_PORT = DEFAULT_REDIS_PORT;
            }
        } catch (Exception e) {
            // 没有运行中的Redis服务器，这是预期的
        }
        
        // 如果没有现有的Redis服务器，尝试启动嵌入式Redis
        if (!existingRedisServer) {
            // 尝试找到一个可用的端口
            REDIS_PORT = findFreePort();
            System.out.println("将在端口 " + REDIS_PORT + " 尝试启动嵌入式Redis服务器");
            
            try {
                // 使用jedis-mock创建一个模拟的Redis服务器
                redisServer = RedisServer.newRedisServer(REDIS_PORT);
                redisServer.start();
                System.out.println("嵌入式Redis服务器已成功启动，端口: " + REDIS_PORT);
            } catch (Exception e) {
                System.err.println("启动Redis失败: " + e.getMessage());
                e.printStackTrace();
                throw new IOException("无法启动嵌入式Redis服务器，必须使用嵌入式Redis", e);
            }
        }

        // Initialize Jedis pool
        JedisPoolConfig poolConfig = new JedisPoolConfig();
        poolConfig.setMaxTotal(10);
        poolConfig.setMaxIdle(5);
        poolConfig.setMinIdle(1);
        poolConfig.setTestOnBorrow(true);
        poolConfig.setTestOnReturn(true);
        
        try {
            jedisPool = new JedisPool(poolConfig, "localhost", REDIS_PORT, 2000);
            // Test connection
            try (redis.clients.jedis.Jedis jedis = jedisPool.getResource()) {
                jedis.ping();
                System.out.println("成功连接到Redis服务器");
            }
        } catch (Exception e) {
            System.err.println("警告: 无法连接到Redis服务器: " + e.getMessage());
            System.err.println("将创建一个模拟的Redis连接池");
            // Create a dummy pool that will throw exceptions when used
            jedisPool = new JedisPool(poolConfig, "localhost", REDIS_PORT, 1000);
        }

        // Initialize Redisson client
        Config config = new Config();
        config.useSingleServer()
              .setAddress("redis://localhost:" + REDIS_PORT)
              .setConnectionMinimumIdleSize(1)
              .setConnectionPoolSize(5)
              .setConnectTimeout(2000);
        
        try {
            redissonClient = Redisson.create(config);
            // Test connection
            redissonClient.getKeys().count();
            System.out.println("成功连接到Redisson客户端");
        } catch (Exception e) {
            System.err.println("警告: 无法初始化Redisson客户端: " + e.getMessage());
            // We'll still create the client, but operations will fail
            redissonClient = Redisson.create(config);
        }

        // Initialize H2 database
        HikariConfig h2Config = new HikariConfig();
        h2Config.setJdbcUrl(H2_DB_URL);
        h2Config.setUsername(H2_USERNAME);
        h2Config.setPassword(H2_PASSWORD);
        h2Config.setMaximumPoolSize(10);
        h2DataSource = new HikariDataSource(h2Config);

        // Create rate limiter table
        try (Connection conn = h2DataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            
            String createTableSQL = 
                "CREATE TABLE IF NOT EXISTS rate_limits (" +
                "id VARCHAR(255) PRIMARY KEY, " +
                "key_name VARCHAR(255) NOT NULL, " +
                "window_start BIGINT NOT NULL, " +
                "count INT NOT NULL, " +
                "expire_at TIMESTAMP NOT NULL" +
                ")";
            
            stmt.execute(createTableSQL);
            System.out.println("H2 database initialized with rate_limits table");
        }

        initialized.set(true);
    }

    /**
     * Stop embedded databases and close connection pools.
     */
    public static synchronized void stop() {
        if (!initialized.get()) {
            return;
        }

        // Close Redisson client
        if (redissonClient != null) {
            try {
                redissonClient.shutdown();
                System.out.println("Redisson客户端已关闭");
            } catch (Exception e) {
                System.err.println("关闭Redisson客户端时出错: " + e.getMessage());
            } finally {
                redissonClient = null;
            }
        }

        // Close Jedis pool
        if (jedisPool != null) {
            try {
                jedisPool.close();
                System.out.println("Jedis连接池已关闭");
            } catch (Exception e) {
                System.err.println("关闭Jedis连接池时出错: " + e.getMessage());
            } finally {
                jedisPool = null;
            }
        }

        // Stop Redis server
        if (redisServer != null) {
            try {
                redisServer.stop();
                System.out.println("嵌入式Redis服务器已停止");
            } catch (Exception e) {
                System.err.println("停止嵌入式Redis服务器时出错: " + e.getMessage());
            } finally {
                redisServer = null;
            }
        }

        // Close H2 data source
        if (h2DataSource != null) {
            h2DataSource.close();
            h2DataSource = null;
            System.out.println("H2 database connection closed");
        }

        initialized.set(false);
    }

    /**
     * Get the Jedis pool for Redis connections.
     * 
     * @return JedisPool instance
     */
    public static JedisPool getJedisPool() {
        if (!initialized.get()) {
            throw new IllegalStateException("嵌入式数据库未初始化。请先调用start()方法。");
        }
        return jedisPool;
    }
    
    /**
     * 找到一个可用的端口
     * 
     * @return 可用的端口号
     */
    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (Exception e) {
            // 如果无法获取随机端口，尝试使用默认端口+随机偏移
            return DEFAULT_REDIS_PORT + (int)(Math.random() * 1000);
        }
    }

    /**
     * Get the Redisson client.
     * 
     * @return RedissonClient instance
     */
    public static RedissonClient getRedissonClient() {
        if (!initialized.get()) {
            throw new IllegalStateException("Embedded databases not initialized. Call start() first.");
        }
        return redissonClient;
    }

    /**
     * Get the H2 data source.
     * 
     * @return HikariDataSource for H2 database
     */
    public static HikariDataSource getH2DataSource() {
        if (!initialized.get()) {
            throw new IllegalStateException("Embedded databases not initialized. Call start() first.");
        }
        return h2DataSource;
    }
}
