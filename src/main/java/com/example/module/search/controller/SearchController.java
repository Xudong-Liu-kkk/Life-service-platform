package com.example.module.search.controller;

import com.example.common.Result;
import com.example.module.search.service.SearchService;
import com.example.module.search.vo.SearchKeywordVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 搜索控制器
 */
@RestController
@RequestMapping("/api/search")
public class SearchController {

    @Autowired
    private SearchService searchService;

    /**
     * 热门搜索关键词
     */
    @GetMapping("/hot-keywords")
    public Result<List<SearchKeywordVO>> getHotKeywords(
            @RequestParam(defaultValue = "10") int limit) {
        return Result.ok(searchService.getHotKeywords(limit));
    }

    /**
     * 记录搜索关键词（用户搜索时前端调用）
     */
    @PostMapping("/record")
    public Result<?> recordSearch(@RequestBody Map<String, String> body) {
        searchService.recordSearch(body.get("keyword"));
        return Result.ok();
    }
}
