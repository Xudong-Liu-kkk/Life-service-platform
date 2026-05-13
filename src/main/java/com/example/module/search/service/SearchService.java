package com.example.module.search.service;

import com.example.module.search.vo.SearchKeywordVO;

import java.util.List;

/**
 * 搜索服务接口
 */
public interface SearchService {

    /**
     * 获取热门搜索关键词（前 N 个）
     */
    List<SearchKeywordVO> getHotKeywords(int limit);

    /**
     * 记录搜索关键词（搜索次数 +1）
     */
    void recordSearch(String keyword);
}
