package com.example.module.favorite.controller;

import com.example.common.Result;
import com.example.config.JwtAuthFilter;
import com.example.module.favorite.service.FavoriteService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/favorite")
public class FavoriteController {

    @Autowired
    private FavoriteService favoriteService;

    /** 切换收藏 */
    @PostMapping("/{merchantId}/toggle")
    public Result<Map<String, Object>> toggle(@PathVariable Long merchantId,
                                              HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(JwtAuthFilter.USER_ID_ATTR);
        boolean favorited = favoriteService.toggle(merchantId, userId);
        return Result.ok(Map.of("favorited", favorited));
    }

    /** 我的收藏 */
    @GetMapping("/my")
    public Result<List<Map<String, Object>>> listMyFavorites(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(JwtAuthFilter.USER_ID_ATTR);
        return Result.ok(favoriteService.listMyFavorites(userId));
    }

    /** 检查是否已收藏 */
    @GetMapping("/check")
    public Result<Map<String, Object>> checkFavorited(@RequestParam Long merchantId,
                                                       HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(JwtAuthFilter.USER_ID_ATTR);
        return Result.ok(Map.of("favorited", favoriteService.isFavorited(merchantId, userId)));
    }
}
