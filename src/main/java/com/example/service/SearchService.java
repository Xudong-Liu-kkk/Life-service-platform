package com.example.service;

import com.example.vo.SearchKeywordVO;

import java.util.List;
import java.util.Map;

public interface SearchService {

    List<SearchKeywordVO> getHotKeywords(int limit);
    void recordSearch(String keyword);

    /** 统一搜索：商户 + 笔记 + 用户 */
    Map<String, Object> searchAll(String keyword, int page, int size);
}
