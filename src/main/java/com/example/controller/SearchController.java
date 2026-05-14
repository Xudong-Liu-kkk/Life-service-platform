package com.example.controller;
import com.example.common.UserContext;

import com.example.common.Result;
import com.example.service.SearchService;
import com.example.vo.SearchKeywordVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/search")
public class SearchController {

    @Autowired private SearchService searchService;

    /** 热门搜索关键词 */
    @GetMapping("/hot-keywords")
    public Result<List<SearchKeywordVO>> getHotKeywords(@RequestParam(defaultValue = "10") int limit) {
        return Result.ok(searchService.getHotKeywords(limit));
    }

    /** 记录搜索关键词 */
    @PostMapping("/record")
    public Result<?> recordSearch(@RequestBody Map<String, String> body) {
        searchService.recordSearch(body.get("keyword"));
        return Result.ok();
    }

    /** 统一搜索：商户 + 笔记 + 用户 */
    @GetMapping("/all")
    public Result<Map<String, Object>> searchAll(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(searchService.searchAll(keyword, page, size));
    }
}
