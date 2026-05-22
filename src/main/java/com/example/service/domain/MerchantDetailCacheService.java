package com.example.service.domain;

import com.example.vo.MerchantVO;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * 商家详情缓存服务。
 */
public interface MerchantDetailCacheService {

    CacheResult get(Long merchantId);

    CacheResult getOrLoad(Long merchantId, Supplier<MerchantVO> loader);

    void put(MerchantVO merchantVO);

    void putEmpty(Long merchantId);

    void evict(Long merchantId);

    /**
     * 区分未命中、命中真实商户、命中空值缓存，避免空值缓存退化成继续查库。
     */
    record CacheResult(boolean hit, boolean empty, MerchantVO merchantVO) {
        public Optional<MerchantVO> toOptional() {
            return Optional.ofNullable(merchantVO);
        }

        public static CacheResult miss() {
            return new CacheResult(false, false, null);
        }

        public static CacheResult hit(MerchantVO merchantVO) {
            return new CacheResult(true, false, merchantVO);
        }

        public static CacheResult emptyHit() {
            return new CacheResult(true, true, null);
        }
    }
}
