package com.example.common;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

/**
 * JWT 工具类——生成和校验 access_token
 */
@Component
public class JwtUtil {

    private final SecretKey secretKey;

    /** JWT 有效期（毫秒） */
    @Value("${jwt.access-token-expiration}")
    private long accessTokenExpiration;

    public JwtUtil(@Value("${jwt.secret}") String secret) {
        // 密钥需要至少 256 位（Base64 编码 32 字节）
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 生成 access_token（JWT），包含 userId 和 role
     */
    public String generateAccessToken(Long userId, Integer role) {
        Date now = new Date();
        return Jwts.builder()
                .claims(Map.of("userId", userId, "role", role))
                .issuedAt(now)
                .expiration(new Date(now.getTime() + accessTokenExpiration))
                .signWith(secretKey)
                .compact();
    }

    /**
     * 解析 JWT，返回 Claims。校验失败抛异常
     */
    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * 校验 token 是否有效，有效返回 true
     */
    public boolean validateToken(String token) {
        try {
            parseToken(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * 从 token 中获取 userId
     */
    public Long getUserId(String token) {
        return parseToken(token).get("userId", Long.class);
    }

    /**
     * 从 token 中获取 role
     */
    public Integer getRole(String token) {
        return parseToken(token).get("role", Integer.class);
    }
}
