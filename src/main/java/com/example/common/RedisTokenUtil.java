package com.example.common;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Redis Token 工具——管理 refresh_token
 */
@Component
public class RedisTokenUtil {

    /** Redis key 前缀 */
    private static final String REFRESH_PREFIX = "refresh:";

    @Autowired
    private StringRedisTemplate redisTemplate;

    /** refresh_token 有效期（毫秒） */
    @Value("${jwt.refresh-token-expiration}")
    private long refreshTokenExpiration;

    /**
     * 生成 refresh_token 并存入 Redis
     *
     * @param userId 用户 ID
     * @return refresh_token（UUID，无业务含义）
     */
    public String generateRefreshToken(Long userId) {
        String token = UUID.randomUUID().toString().replace("-", "");
        // key: "refresh:userId", value: token, 设置过期时间
        redisTemplate.opsForValue().set(
                REFRESH_PREFIX + userId,
                token,
                refreshTokenExpiration,
                TimeUnit.MILLISECONDS
        );
        return token;
    }

    /**
     * 验证 refresh_token 是否有效
     *
     * @param userId 用户 ID
     * @param token  客户端传来的 refresh_token
     * @return true=有效
     */
    public boolean validateRefreshToken(Long userId, String token) {
        String storedToken = redisTemplate.opsForValue().get(REFRESH_PREFIX + userId);
        return storedToken != null && storedToken.equals(token);
    }

    /**
     * 删除 refresh_token（踢人/封号用）
     *
     * @param userId 用户 ID
     */
    public void deleteRefreshToken(Long userId) {
        redisTemplate.delete(REFRESH_PREFIX + userId);
    }
}
