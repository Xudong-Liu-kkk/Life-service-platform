package com.example.service.impl;

import com.example.service.domain.MerchantDetailCacheService;
import com.example.vo.MerchantVO;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 商家详情缓存：本地缓存挡热点，Redis 缓存挡数据库，空值缓存挡穿透。
 */
@Service
@Profile("!test")
@lombok.extern.slf4j.Slf4j
public class MerchantDetailCacheServiceImpl implements MerchantDetailCacheService {
    private static final String KEY_PREFIX = "cache:merchant:detail:";
    private static final String LOCK_KEY_PREFIX = "lock:merchant:detail:";
    private static final Duration BASE_TTL = Duration.ofMinutes(30);
    private static final Duration EMPTY_TTL = Duration.ofMinutes(5);
    private static final Duration PHYSICAL_TTL = Duration.ofHours(2);
    private static final Duration LOCK_TTL = Duration.ofSeconds(10);
    private static final int LOCK_RETRY_TIMES = 3;
    private static final Duration LOCK_RETRY_SLEEP = Duration.ofMillis(50);
    private static final CachedMerchant EMPTY_CACHE = new CachedMerchant(null, true);

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final ExecutorService rebuildExecutor = Executors.newFixedThreadPool(2, r -> {
        Thread thread = new Thread(r, "merchant-detail-cache-rebuild");
        thread.setDaemon(true);
        return thread;
    });
    private final Cache<Long, CachedMerchant> localCache = Caffeine.newBuilder()
            .maximumSize(10_000)
            .expireAfterWrite(30, TimeUnit.SECONDS)
            .build();

    public MerchantDetailCacheServiceImpl(StringRedisTemplate stringRedisTemplate, ObjectMapper objectMapper) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void logCacheEnabled() {
        log.info("商户详情缓存已启用，Redis key 前缀={}", KEY_PREFIX);
    }

    @Override
    public CacheResult get(Long merchantId) {
        if (merchantId == null) {
            return CacheResult.miss();
        }
        // 先查本地缓存，扛住高频重复请求。
        CachedMerchant local = localCache.getIfPresent(merchantId);
        if (local != null) {
            return local.toCacheResult();
        }

        // 本地没命中再查 Redis，Redis 里空串代表空值缓存。
        String raw = stringRedisTemplate.opsForValue().get(key(merchantId));
        if (raw == null) {
            return CacheResult.miss();
        }
        if (raw.isBlank()) {
            localCache.put(merchantId, EMPTY_CACHE);
            return CacheResult.emptyHit();
        }
        try {
            CachedValue cachedValue = readCachedValue(raw);
            if (cachedValue == null || cachedValue.merchantVO() == null) {
                return CacheResult.miss();
            }
            if (!cachedValue.expired()) {
                localCache.put(merchantId, new CachedMerchant(cachedValue.merchantVO(), false));
            }
            return CacheResult.hit(cachedValue.merchantVO());
        } catch (JsonProcessingException e) {
            log.warn("商户详情缓存反序列化失败，merchantId={}", merchantId, e);
            return CacheResult.miss();
        }
    }

    @Override
    public CacheResult getOrLoad(Long merchantId, Supplier<MerchantVO> loader) {
        if (merchantId == null) {
            return CacheResult.miss();
        }
        CachedMerchant local = localCache.getIfPresent(merchantId);
        if (local != null) {
            return local.toCacheResult();
        }

        String raw = stringRedisTemplate.opsForValue().get(key(merchantId));
        if (raw != null) {
            return handleRedisHit(merchantId, raw, loader);
        }
        return loadWithMutex(merchantId, loader);
    }

    @Override
    public void put(MerchantVO merchantVO) {
        if (merchantVO == null || merchantVO.getId() == null) {
            return;
        }
        // 先更新本地缓存，再写 Redis，保证短时间内读取更快。
        localCache.put(merchantVO.getId(), new CachedMerchant(merchantVO, false));
        try {
            stringRedisTemplate.opsForValue().set(
                    key(merchantVO.getId()),
                    objectMapper.writeValueAsString(wrap(merchantVO)),
                    PHYSICAL_TTL);
        } catch (JsonProcessingException e) {
            log.warn("商户详情缓存序列化失败，merchantId={}", merchantVO.getId(), e);
        }
    }

    @Override
    public void putEmpty(Long merchantId) {
        if (merchantId == null) {
            return;
        }
        // 空值缓存只保留短 TTL，防止不存在的商户被长期误判。
        localCache.put(merchantId, EMPTY_CACHE);
        stringRedisTemplate.opsForValue().set(key(merchantId), "", EMPTY_TTL);
    }

    @Override
    public void evict(Long merchantId) {
        if (merchantId == null) {
            return;
        }
        // 详情缓存失效时，本地和 Redis 一起删掉。
        localCache.invalidate(merchantId);
        stringRedisTemplate.delete(key(merchantId));
    }

    private CacheResult handleRedisHit(Long merchantId, String raw, Supplier<MerchantVO> loader) {
        if (raw.isBlank()) {
            localCache.put(merchantId, EMPTY_CACHE);
            return CacheResult.emptyHit();
        }
        try {
            CachedValue cachedValue = readCachedValue(raw);
            if (cachedValue == null || cachedValue.merchantVO() == null) {
                return loadWithMutex(merchantId, loader);
            }

            // 逻辑过期时当前请求仍返回旧值，只让一个后台线程去重建缓存。
            if (cachedValue.expired()) {
                rebuildAsyncIfLocked(merchantId, loader);
            } else {
                localCache.put(merchantId, new CachedMerchant(cachedValue.merchantVO(), false));
            }
            return CacheResult.hit(cachedValue.merchantVO());
        } catch (JsonProcessingException e) {
            log.warn("商户详情缓存反序列化失败，merchantId={}", merchantId, e);
            return loadWithMutex(merchantId, loader);
        }
    }

    private CacheResult loadWithMutex(Long merchantId, Supplier<MerchantVO> loader) {
        String token = UUID.randomUUID().toString();
        boolean locked = tryLock(merchantId, token);
        if (!locked) {
            CacheResult retryHit = retryReadCache(merchantId);
            if (retryHit.hit()) {
                return retryHit;
            }
            return CacheResult.miss();
        }
        try {
            // 拿到锁后再读一次，避免等待锁期间其他线程已经重建完成。
            CacheResult doubleCheck = get(merchantId);
            if (doubleCheck.hit()) {
                return doubleCheck;
            }
            MerchantVO merchantVO = loader.get();
            if (merchantVO == null) {
                putEmpty(merchantId);
                return CacheResult.emptyHit();
            }
            put(merchantVO);
            return CacheResult.hit(merchantVO);
        } finally {
            unlock(merchantId, token);
        }
    }

    private CacheResult retryReadCache(Long merchantId) {
        for (int i = 0; i < LOCK_RETRY_TIMES; i++) {
            sleepQuietly(LOCK_RETRY_SLEEP);
            CacheResult result = get(merchantId);
            if (result.hit()) {
                return result;
            }
        }
        return CacheResult.miss();
    }

    private void rebuildAsyncIfLocked(Long merchantId, Supplier<MerchantVO> loader) {
        String token = UUID.randomUUID().toString();
        if (!tryLock(merchantId, token)) {
            return;
        }
        rebuildExecutor.submit(() -> {
            try {
                MerchantVO fresh = loader.get();
                if (fresh == null) {
                    putEmpty(merchantId);
                } else {
                    put(fresh);
                }
            } catch (RuntimeException e) {
                log.warn("商户详情缓存异步重建失败，merchantId={}", merchantId, e);
            } finally {
                unlock(merchantId, token);
            }
        });
    }

    private boolean tryLock(Long merchantId, String token) {
        Boolean success = stringRedisTemplate.opsForValue()
                .setIfAbsent(lockKey(merchantId), token, LOCK_TTL);
        return Boolean.TRUE.equals(success);
    }

    private void unlock(Long merchantId, String token) {
        String lockKey = lockKey(merchantId);
        // 锁过期后可能被其他线程重新获取，释放前校验 token，避免误删别人的锁。
        if (token.equals(stringRedisTemplate.opsForValue().get(lockKey))) {
            stringRedisTemplate.delete(lockKey);
        }
    }

    private CachedValue readCachedValue(String raw) throws JsonProcessingException {
        if (raw.contains("\"logicalExpireAt\"")) {
            CacheEnvelope envelope = objectMapper.readValue(raw, CacheEnvelope.class);
            LocalDateTime logicalExpireAt = envelope.logicalExpireAt() == null || envelope.logicalExpireAt().isBlank()
                    ? null : LocalDateTime.parse(envelope.logicalExpireAt());
            return new CachedValue(envelope.merchantVO(), logicalExpireAt);
        }
        // 兼容旧版 Redis JSON，避免上线后旧缓存反序列化失败。
        return new CachedValue(objectMapper.readValue(raw, MerchantVO.class), LocalDateTime.now().plus(BASE_TTL));
    }

    private CacheEnvelope wrap(MerchantVO merchantVO) {
        Duration ttl = BASE_TTL.plusMinutes(ThreadLocalRandom.current().nextInt(0, 11));
        return new CacheEnvelope(merchantVO, LocalDateTime.now().plus(ttl).toString());
    }

    private void sleepQuietly(Duration duration) {
        try {
            TimeUnit.MILLISECONDS.sleep(duration.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private String key(Long merchantId) {
        return KEY_PREFIX + merchantId;
    }

    private String lockKey(Long merchantId) {
        return LOCK_KEY_PREFIX + merchantId;
    }

    private record CachedMerchant(MerchantVO merchantVO, boolean empty) {
        CacheResult toCacheResult() {
            return empty ? CacheResult.emptyHit() : CacheResult.hit(merchantVO);
        }
    }

    private record CacheEnvelope(MerchantVO merchantVO, String logicalExpireAt) {
    }

    private record CachedValue(MerchantVO merchantVO, LocalDateTime logicalExpireAt) {
        boolean expired() {
            return logicalExpireAt == null || LocalDateTime.now().isAfter(logicalExpireAt);
        }
    }
}
