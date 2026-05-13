package com.example.module.search.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.module.search.entity.SearchKeyword;
import com.example.module.search.mapper.SearchKeywordMapper;
import com.example.module.search.service.SearchService;
import com.example.module.search.vo.SearchKeywordVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 搜索服务实现
 */
@Service
public class SearchServiceImpl implements SearchService {

    @Autowired
    private SearchKeywordMapper searchKeywordMapper;

    @Override
    public List<SearchKeywordVO> getHotKeywords(int limit) {
        List<SearchKeyword> list = searchKeywordMapper.selectList(
                new LambdaQueryWrapper<SearchKeyword>()
                        .orderByDesc(SearchKeyword::getSearchCount)
                        .last("LIMIT " + limit));

        return list.stream()
                .map(k -> SearchKeywordVO.builder()
                        .keyword(k.getKeyword())
                        .searchCount(k.getSearchCount())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    public void recordSearch(String keyword) {
        if (keyword == null || keyword.isBlank()) return;

        // 尝试更新已有记录的计数
        LambdaUpdateWrapper<SearchKeyword> wrapper = new LambdaUpdateWrapper<>();
        wrapper.setSql("search_count = search_count + 1")
                .eq(SearchKeyword::getKeyword, keyword);

        int updated = searchKeywordMapper.update(null, wrapper);

        // 如果没有这条记录，新增
        if (updated == 0) {
            SearchKeyword kw = new SearchKeyword();
            kw.setKeyword(keyword);
            kw.setSearchCount(1);
            searchKeywordMapper.insert(kw);
        }
    }
}
