package com.example.service.domain;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.vo.MerchantVO;

/**
 * 商户列表缓存服务。
 *
 * <p>这个缓存只保存低维度列表查询结果，比如首页分类列表、最新入驻和评分最高。
 * 附近商户是位置敏感查询，不在这里缓存完整分页结果，避免经纬度维度导致 key 膨胀。
 * 单个商户详情仍然由 {@link MerchantDetailCacheService} 负责，避免列表缓存和详情缓存职责混在一起。</p>
 */
public interface MerchantListCacheService {

    Page<MerchantVO> get(Query query);

    void put(Query query, Page<MerchantVO> page);

    void evictAll();

    void evictCategory(Long categoryId);

    /**
     * 列表缓存查询条件。只放会影响 /api/merchant 列表结果的参数，关键词搜索统一走 /api/search/all。
     */
    record Query(int page, int size, Long categoryId, String sortBy) {
    }
}
