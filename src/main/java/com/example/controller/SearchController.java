package com.example.controller;
import com.example.common.UserContext;

import com.example.common.Result;
import com.example.service.SearchService;
import com.example.vo.SearchKeywordVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/search")
public class SearchController {

    @Autowired private SearchService searchService;

    /** 热门搜索关键词。 */
    @GetMapping("/hot-keywords")
    public Result<List<SearchKeywordVO>> getHotKeywords(@RequestParam(defaultValue = "10") int limit) {
        return Result.ok(searchService.getHotKeywords(limit));
    }

    /** 搜索建议：热门词 + 商户 + 笔记 + 用户。 */
    @GetMapping("/suggest")
    public Result<List<String>> suggest(@RequestParam(required = false) String keyword,
                                        @RequestParam(defaultValue = "8") int limit) {
        return Result.ok(searchService.suggest(keyword, limit));
    }

    /** 商户名称联想：输入阶段只返回商户卡片字段，避免混入历史词、笔记或用户。 */
    @GetMapping("/merchant-suggestions")
    public Result<List<Map<String, Object>>> merchantSuggestions(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "8") int limit,
            @RequestParam(required = false) Long merchantCategoryId) {
        return Result.ok(searchService.merchantSuggestions(keyword, limit, merchantCategoryId));
    }

    /** 记录搜索关键词。 */
    @PostMapping("/record")
    public Result<?> recordSearch(@RequestBody Map<String, String> body) {
        searchService.recordSearch(body.get("keyword"));
        return Result.ok();
    }

    /** 统一搜索：商户 + 笔记 + 用户。 */
    @GetMapping("/all")
    public Result<Map<String, Object>> searchAll(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Long merchantCategoryId,
            @RequestParam(defaultValue = "latest") String sortBy,
            @RequestParam(required = false) BigDecimal lat,
            @RequestParam(required = false) BigDecimal lng) {
        return Result.ok(searchService.searchAll(keyword, page, size, merchantCategoryId, sortBy, lat, lng));
    }
}
