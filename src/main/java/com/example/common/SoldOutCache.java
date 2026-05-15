package com.example.common;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * Caffeine 本地缓存 —— 秒杀售罄标记
 * <p>
 * key = couponId, value = true（已售罄）
 * 请求先查此缓存，命中则直接拒绝，无需访问 Redis，纳秒级返回
 * </p>
 */
@Component
public class SoldOutCache {

    /** 写入后 5 分钟自动过期，防止内存泄漏 + 秒杀时间窗口重合 */
    private final Cache<Long, Boolean> cache = Caffeine.newBuilder()
            .maximumSize(1000)
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .build();

    /** 标记售罄 */
    public void markSoldOut(Long couponId) {
        cache.put(couponId, Boolean.TRUE);
    }

    /** 检查是否已售罄 */
    public boolean isSoldOut(Long couponId) {
        return Boolean.TRUE.equals(cache.getIfPresent(couponId));
    }

    /** 清除标记（秒杀活动重置时使用） */
    public void clear(Long couponId) {
        cache.invalidate(couponId);
    }

    /** 当前缓存大小（监控用） */
    public long size() {
        return cache.estimatedSize();
    }
}
