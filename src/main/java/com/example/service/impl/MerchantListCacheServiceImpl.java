package com.example.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.service.domain.MerchantListCacheService;
import com.example.vo.MerchantVO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.annotation.PostConstruct;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * 商户列表缓存：缓存“某个筛选条件下的一页商户卡片”。
 *
 * <p>列表缓存和详情缓存不是一回事：
 * 列表缓存回答“这一页有哪些卡片”，详情缓存回答“某个商户完整信息是什么”。
 * 商户发生变更时递增版本号，让旧列表 key 自然过期，避免全量扫描删除。</p>
 */
@Slf4j
@Service
@Profile("!test")
public class MerchantListCacheServiceImpl implements MerchantListCacheService {
    private static final String KEY_PREFIX = "cache:merchant:list:";
    private static final String VERSION_KEY_PREFIX = "cache:merchant:list:version:cat:";
    private static final Duration BASE_TTL = Duration.ofMinutes(10);

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final Cache<String, PageSnapshot> localCache = Caffeine.newBuilder()
            .maximumSize(2_000)
            .expireAfterWrite(20, TimeUnit.SECONDS)
            .build();

    public MerchantListCacheServiceImpl(StringRedisTemplate stringRedisTemplate, ObjectMapper objectMapper) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void logCacheEnabled() {
        log.info("商户列表缓存已启用，Redis key 前缀={}", KEY_PREFIX);
    }

    @Override
    public Page<MerchantVO> get(Query query) {
        String key = buildKey(query);
        // 本地缓存先挡一层，避免频繁序列化 Redis 数据。
        PageSnapshot local = localCache.getIfPresent(key);
        if (local != null) {
            return local.toPage();
        }

        // Redis 里的列表缓存是整页快照，没命中就回源。
        String raw = stringRedisTemplate.opsForValue().get(key);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            PageSnapshot snapshot = objectMapper.readValue(raw, PageSnapshot.class);
            localCache.put(key, snapshot);
            return snapshot.toPage();
        } catch (JsonProcessingException e) {
            log.warn("商户列表缓存反序列化失败，key={}", key, e);
            return null;
        }
    }

    @Override
    public void put(Query query, Page<MerchantVO> page) {
        if (page == null) {
            return;
        }
        String key = buildKey(query);
        // 列表缓存只保存轻量快照，避免把分页实现细节直接暴露进 Redis。
        PageSnapshot snapshot = PageSnapshot.from(page);
        localCache.put(key, snapshot);
        try {
            stringRedisTemplate.opsForValue().set(
                    key,
                    objectMapper.writeValueAsString(snapshot),
                    BASE_TTL.plusMinutes(ThreadLocalRandom.current().nextInt(0, 4)));
        } catch (JsonProcessingException e) {
            log.warn("商户列表缓存序列化失败，key={}", key, e);
        }
    }

    @Override
    public void evictAll() {
        // 全量失效只作为兜底能力；日常商户/评价变化优先按分类失效，避免重建所有分类列表。
        localCache.invalidateAll();
        log.info("已清空本地商户列表缓存，Redis 分类版本号将随各分类变更单独递增");
    }

    @Override
    public void evictCategory(Long categoryId) {
        // 一个商户只属于一个分类，评价/评分变化只需要让该分类的列表 key 换版本。
        localCache.asMap().keySet().removeIf(key -> key.startsWith(categoryKeyPrefix(categoryId)));
        stringRedisTemplate.opsForValue().increment(versionKey(categoryId));
    }

    private String buildKey(Query query) {
        // 分类版本号 + 查询摘要，保证同一分类变更时只淘汰该分类列表缓存。
        return categoryKeyPrefix(query.categoryId()) + "v:" + currentVersion(query) + ":" + digest(normalize(query));
    }

    private String currentVersion(Query query) {
        String versionKey = versionKey(query.categoryId());
        String version = stringRedisTemplate.opsForValue().get(versionKey);
        if (version != null && !version.isBlank()) {
            return version;
        }
        stringRedisTemplate.opsForValue().setIfAbsent(versionKey, "1");
        return Optional.ofNullable(stringRedisTemplate.opsForValue().get(versionKey)).orElse("1");
    }

    private String versionKey(Long categoryId) {
        return VERSION_KEY_PREFIX + categoryId;
    }

    private String categoryKeyPrefix(Long categoryId) {
        return KEY_PREFIX + "cat:" + categoryId + ":";
    }

    private String normalize(Query query) {
        return query.page() + "|"
                + query.size() + "|"
                + nullable(query.categoryId()) + "|"
                + nullable(trimToNull(query.sortBy()));
    }

    private String nullable(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private String digest(String raw) {
        try {
            MessageDigest md5 = MessageDigest.getInstance("MD5");
            return HexFormat.of().formatHex(md5.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("MD5 digest is unavailable", e);
        }
    }

    /**
     * Redis 里保存轻量快照，不直接保存 MyBatis-Plus Page，避免序列化框架细节进入缓存格式。
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    private static class PageSnapshot {
        private long current;
        private long size;
        private long total;
        private List<MerchantVO> records;

        static PageSnapshot from(Page<MerchantVO> page) {
            return new PageSnapshot(page.getCurrent(), page.getSize(), page.getTotal(), page.getRecords());
        }

        Page<MerchantVO> toPage() {
            Page<MerchantVO> page = new Page<>(current, size, total);
            page.setRecords(records == null ? List.of() : records);
            return page;
        }
    }
}
