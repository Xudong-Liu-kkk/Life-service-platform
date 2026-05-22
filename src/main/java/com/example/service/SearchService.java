package com.example.service;

import com.example.vo.SearchKeywordVO;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public interface SearchService {

    List<SearchKeywordVO> getHotKeywords(int limit);
    List<String> suggest(String keyword, int limit);
    List<Map<String, Object>> merchantSuggestions(String keyword, int limit, Long merchantCategoryId);
    void recordSearch(String keyword);

    /** 统一搜索：商户 + 笔记 + 用户 */
    Map<String, Object> searchAll(String keyword, int page, int size);

    /** 统一搜索：可选限定商户分类，用户和笔记不受分类影响。 */
    Map<String, Object> searchAll(String keyword, int page, int size, Long merchantCategoryId);

    /** 统一搜索：商户结果可按附近、评分、最新排序，用户和笔记不受商户筛选影响。 */
    Map<String, Object> searchAll(String keyword, int page, int size, Long merchantCategoryId,
                                  String sortBy, BigDecimal lat, BigDecimal lng);
}
