# Java Rate Limiter Implementations

这个项目提供了使用不同数据库技术实现的速率限制器（Rate Limiter）。速率限制是一种控制API请求频率的技术，可以防止系统过载，保护服务免受恶意攻击或过度使用。项目集成了嵌入式数据库，便于本地测试和开发，无需安装外部依赖。

## 项目结构

项目包含以下几种速率限制器实现：

1. **Redis 实现**
   - `RedisTokenBucketRateLimiter`: 基于令牌桶算法的Redis实现
   - `RedisSlidingWindowRateLimiter`: 基于滑动窗口算法的Redis实现
   - `RedissonRateLimiter`: 使用Redisson客户端的速率限制器实现

2. **MySQL/H2 实现**
   - `MySQLRateLimiter`: 基于固定窗口算法的MySQL/H2实现

3. **内存实现**
   - `GuavaRateLimiter`: 基于Google Guava的内存速率限制器实现

4. **嵌入式数据库管理**
   - `EmbeddedDatabaseManager`: 管理嵌入式Redis和H2数据库，便于本地测试

## 速率限制算法

项目中实现了几种常见的速率限制算法：

1. **令牌桶算法 (Token Bucket)**
   - 系统以固定速率向桶中添加令牌
   - 每个请求需要消耗一个或多个令牌才能被处理
   - 如果桶中没有足够的令牌，请求将被拒绝
   - 适合处理突发流量

2. **滑动窗口算法 (Sliding Window)**
   - 跟踪一个时间窗口内的请求数量
   - 窗口随时间滑动，过期的请求会被移除计数
   - 提供比固定窗口更平滑的速率限制

3. **固定窗口算法 (Fixed Window)**
   - 将时间分割成固定大小的窗口（如1分钟）
   - 在每个窗口内限制请求数量
   - 实现简单，但在窗口边界可能出现突发流量

## 使用方法

所有实现都遵循相同的`RateLimiter`接口，包含以下主要方法：

```java
boolean isAllowed(String key, int permits);  // 检查是否允许请求通过
boolean isAllowed(String key);               // 简化版本，获取单个许可
void reset(String key);                      // 重置特定键的速率限制
```

### 示例：使用Guava内存速率限制器

```java
// 创建一个每秒允许5个请求的速率限制器，10分钟不活动后过期
RateLimiter rateLimiter = new GuavaRateLimiter(5.0, 10);

// 检查用户请求是否允许
String userId = "user123";
boolean allowed = rateLimiter.isAllowed(userId);

// 重置用户的速率限制
rateLimiter.reset(userId);
```

### 示例：使用Redis令牌桶速率限制器

```java
// 使用嵌入式Redis（无需安装Redis服务器）
EmbeddedDatabaseManager.start();
JedisPool jedisPool = EmbeddedDatabaseManager.getJedisPool();

// 创建一个容量为10，每秒补充1个令牌的速率限制器
RateLimiter rateLimiter = new RedisTokenBucketRateLimiter(
    jedisPool, 10, 1, "ratelimiter:token", 3600);

// 检查用户请求是否允许
String userId = "user123";
boolean allowed = rateLimiter.isAllowed(userId);

// 使用完毕后关闭嵌入式数据库
EmbeddedDatabaseManager.stop();
```

## 分布式环境中的应用

- **Redis实现**适用于分布式环境，可以跨多个服务实例共享速率限制状态
- **MySQL实现**适合与现有关系数据库集成的系统
- **内存实现**仅适用于单节点应用，不建议在分布式环境中使用

## 性能考虑

- Redis实现通常提供最佳性能，特别是在高并发环境中
- 所有数据库实现都使用了原子操作来确保并发安全
- 对于高流量系统，建议使用连接池和适当的缓存策略

## 依赖

项目使用Maven管理依赖，主要依赖包括：

- Jedis和Redisson (Redis客户端)
- MySQL Connector和HikariCP
- Google Guava
- embedded-redis (嵌入式Redis服务器)
- H2 Database (嵌入式关系型数据库)

## 运行示例

查看`RateLimiterExample`类获取每种实现的完整使用示例。根据您的环境配置相应的数据库连接参数。
