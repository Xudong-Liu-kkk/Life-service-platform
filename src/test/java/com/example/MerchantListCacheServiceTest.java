package com.example;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.service.domain.MerchantListCacheService.Query;
import com.example.service.impl.MerchantListCacheServiceImpl;
import com.example.vo.MerchantVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MerchantListCacheServiceTest {

    @Test
    @DisplayName("列表缓存写入后命中本地缓存，不再访问 Redis 读取列表")
    void localCacheHitSkipsRedisRead() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("cache:merchant:list:version:cat:1")).thenReturn("1");
        MerchantListCacheServiceImpl cacheService = new MerchantListCacheServiceImpl(redisTemplate, new ObjectMapper().findAndRegisterModules());

        cacheService.put(query(), page("本地列表缓存店"));
        Page<MerchantVO> cached = cacheService.get(query());

        assertEquals(1, cached.getRecords().size());
        assertEquals("本地列表缓存店", cached.getRecords().get(0).getName());
        verify(valueOperations, never()).get(startsWith("cache:merchant:list:cat:1:v:1:"));
    }

    @Test
    @DisplayName("列表缓存命中 Redis 后会还原分页数据")
    void redisHitRestoresPage() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("cache:merchant:list:version:cat:1")).thenReturn("1");
        when(valueOperations.get(startsWith("cache:merchant:list:cat:1:v:1:")))
                .thenReturn("{\"current\":1,\"size\":10,\"total\":1,\"records\":[{\"id\":7,\"name\":\"Redis列表缓存店\"}]}");
        MerchantListCacheServiceImpl cacheService = new MerchantListCacheServiceImpl(redisTemplate, new ObjectMapper().findAndRegisterModules());

        Page<MerchantVO> cached = cacheService.get(query());

        assertNotNull(cached);
        assertEquals(1, cached.getTotal());
        assertEquals(7L, cached.getRecords().get(0).getId());
        assertEquals("Redis列表缓存店", cached.getRecords().get(0).getName());
    }

    @Test
    @DisplayName("列表缓存按分类维护版本号，失效一个分类不会影响另一个分类")
    void evictCategoryOnlyBumpsThatCategoryVersion() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("cache:merchant:list:version:cat:1")).thenReturn("1", "2");
        when(valueOperations.get("cache:merchant:list:version:cat:2")).thenReturn("1");
        MerchantListCacheServiceImpl cacheService = new MerchantListCacheServiceImpl(redisTemplate, new ObjectMapper().findAndRegisterModules());

        Query categoryOne = query(1L);
        Query categoryTwo = query(2L);
        cacheService.put(categoryOne, page("分类1列表缓存店"));
        cacheService.put(categoryTwo, page("分类2列表缓存店"));

        cacheService.evictCategory(1L);
        Page<MerchantVO> categoryOneCache = cacheService.get(categoryOne);
        Page<MerchantVO> categoryTwoCache = cacheService.get(categoryTwo);

        assertNull(categoryOneCache);
        assertEquals("分类2列表缓存店", categoryTwoCache.getRecords().get(0).getName());
        verify(valueOperations).increment("cache:merchant:list:version:cat:1");
        verify(valueOperations, never()).increment("cache:merchant:list:version:cat:2");
    }

    private Query query() {
        return query(1L);
    }

    private Query query(Long categoryId) {
        return new Query(1, 10, categoryId, "latest");
    }

    private Page<MerchantVO> page(String name) {
        Page<MerchantVO> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(MerchantVO.builder().id(1L).name(name).build()));
        return page;
    }
}
