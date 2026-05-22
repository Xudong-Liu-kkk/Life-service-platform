package com.example.search;

import java.util.List;
import java.util.Map;

/**
 * 商户搜索索引仓储。实现层可以使用 Elasticsearch，调用方只关心搜索结果卡片。
 */
public interface MerchantSearchRepository {

    List<Map<String, Object>> search(String keyword, int limit, Long merchantCategoryId);

    void save(MerchantSearchDocument document);

    void delete(Long merchantId);

    void recreateIndex();
}
