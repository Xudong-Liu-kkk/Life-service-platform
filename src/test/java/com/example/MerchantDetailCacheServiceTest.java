package com.example;

import com.example.service.impl.MerchantDetailCacheServiceImpl;
import com.example.vo.MerchantVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MerchantDetailCacheServiceTest {

    @Test
    @DisplayName("商户缓存命中本地缓存时不再访问 Redis")
    void localCacheHitSkipsRedis() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        MerchantDetailCacheServiceImpl cacheService = new MerchantDetailCacheServiceImpl(redisTemplate, new ObjectMapper());
        MerchantVO merchantVO = MerchantVO.builder().id(1L).name("本地缓存店").build();

        cacheService.put(merchantVO);
        var cached = cacheService.get(1L);

        assertTrue(cached.hit());
        assertFalse(cached.empty());
        assertEquals("本地缓存店", cached.merchantVO().getName());
        verify(valueOperations, never()).get(anyString());
    }

    @Test
    @DisplayName("商户缓存命中 Redis 后会回填本地缓存")
    void redisHitBackfillsLocalCache() throws Exception {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
        MerchantVO merchantVO = MerchantVO.builder().id(2L).name("Redis 缓存店").build();
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("cache:merchant:detail:2")).thenReturn(objectMapper.writeValueAsString(merchantVO));
        MerchantDetailCacheServiceImpl cacheService = new MerchantDetailCacheServiceImpl(redisTemplate, objectMapper);

        var first = cacheService.get(2L);
        var second = cacheService.get(2L);

        assertTrue(first.hit());
        assertTrue(second.hit());
        assertFalse(second.empty());
        assertEquals("Redis 缓存店", second.merchantVO().getName());
        verify(valueOperations, times(1)).get("cache:merchant:detail:2");
    }

    @Test
    @DisplayName("商户缓存命中新版逻辑过期结构后会回填本地缓存")
    void redisEnvelopeHitBackfillsLocalCache() throws Exception {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
        MerchantVO merchantVO = MerchantVO.builder().id(7L).name("逻辑缓存店").build();
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("cache:merchant:detail:7")).thenReturn(objectMapper.writeValueAsString(Map.of(
                "merchantVO", merchantVO,
                "logicalExpireAt", LocalDateTime.now().plusMinutes(5).toString()
        )));
        MerchantDetailCacheServiceImpl cacheService = new MerchantDetailCacheServiceImpl(redisTemplate, objectMapper);

        var first = cacheService.get(7L);
        var second = cacheService.get(7L);

        assertTrue(first.hit());
        assertTrue(second.hit());
        assertEquals("逻辑缓存店", second.merchantVO().getName());
        verify(valueOperations, times(1)).get("cache:merchant:detail:7");
    }

    @Test
    @DisplayName("空值缓存命中后会记入本地缓存并拦截后续访问")
    void emptyCacheBackfillsLocalEmptyMarker() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("cache:merchant:detail:3")).thenReturn("");
        MerchantDetailCacheServiceImpl cacheService = new MerchantDetailCacheServiceImpl(redisTemplate, new ObjectMapper());

        var first = cacheService.get(3L);
        var second = cacheService.get(3L);

        assertTrue(first.hit());
        assertTrue(first.empty());
        assertTrue(second.hit());
        assertTrue(second.empty());
        verify(valueOperations, times(1)).get("cache:merchant:detail:3");
    }

    @Test
    @DisplayName("失效商户缓存时同时删除本地缓存和 Redis")
    void evictClearsLocalAndRedis() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        MerchantDetailCacheServiceImpl cacheService = new MerchantDetailCacheServiceImpl(redisTemplate, new ObjectMapper());
        cacheService.put(MerchantVO.builder().id(4L).name("待失效店").build());

        cacheService.evict(4L);
        var cached = cacheService.get(4L);

        assertFalse(cached.hit());
        verify(redisTemplate).delete("cache:merchant:detail:4");
        verify(valueOperations).get("cache:merchant:detail:4");
    }

    @Test
    @DisplayName("Redis 命中逻辑过期数据时返回旧值并异步重建缓存")
    void logicalExpiredRedisHitReturnsStaleAndRefreshesAsync() throws Exception {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
        MerchantDetailCacheServiceImpl cacheService = new MerchantDetailCacheServiceImpl(redisTemplate, objectMapper);
        MerchantVO stale = MerchantVO.builder().id(5L).name("旧商户").build();
        MerchantVO fresh = MerchantVO.builder().id(5L).name("新商户").build();
        CountDownLatch refreshed = new CountDownLatch(1);
        AtomicReference<String> lockToken = new AtomicReference<>();

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("cache:merchant:detail:5")).thenReturn(objectMapper.writeValueAsString(Map.of(
                "merchantVO", stale,
                "logicalExpireAt", LocalDateTime.now().minusSeconds(1).toString()
        )));
        when(valueOperations.setIfAbsent(eq("lock:merchant:detail:5"), anyString(), any(Duration.class))).thenAnswer(invocation -> {
            lockToken.set(invocation.getArgument(1));
            return true;
        });
        when(valueOperations.get("lock:merchant:detail:5")).thenAnswer(invocation -> lockToken.get());
        doAnswer(invocation -> {
            refreshed.countDown();
            return null;
        }).when(valueOperations).set(eq("cache:merchant:detail:5"), contains("新商户"), any(Duration.class));

        var result = cacheService.getOrLoad(5L, () -> fresh);

        assertTrue(result.hit());
        assertEquals("旧商户", result.merchantVO().getName());
        assertTrue(refreshed.await(1, TimeUnit.SECONDS));
        verify(valueOperations).setIfAbsent(eq("lock:merchant:detail:5"), anyString(), any(Duration.class));
        verify(redisTemplate).delete("lock:merchant:detail:5");
    }

    @Test
    @DisplayName("Redis 未命中时只有拿到互斥锁的线程回源")
    void redisMissUsesMutexBeforeLoadingDatabase() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        MerchantDetailCacheServiceImpl cacheService = new MerchantDetailCacheServiceImpl(redisTemplate, new ObjectMapper());
        AtomicInteger loads = new AtomicInteger();
        AtomicReference<String> lockToken = new AtomicReference<>();

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("cache:merchant:detail:6")).thenReturn(null);
        when(valueOperations.setIfAbsent(eq("lock:merchant:detail:6"), anyString(), any(Duration.class))).thenAnswer(invocation -> {
            lockToken.set(invocation.getArgument(1));
            return true;
        });
        when(valueOperations.get("lock:merchant:detail:6")).thenAnswer(invocation -> lockToken.get());

        var result = cacheService.getOrLoad(6L, () -> {
            loads.incrementAndGet();
            return MerchantVO.builder().id(6L).name("回源商户").build();
        });

        assertTrue(result.hit());
        assertEquals("回源商户", result.merchantVO().getName());
        assertEquals(1, loads.get());
        verify(valueOperations).setIfAbsent(eq("lock:merchant:detail:6"), anyString(), any(Duration.class));
        verify(redisTemplate).delete("lock:merchant:detail:6");
    }
}
