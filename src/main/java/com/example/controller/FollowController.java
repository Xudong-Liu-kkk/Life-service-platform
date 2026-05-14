package com.example.controller;

import com.example.common.Result;
import com.example.config.AuthInterceptor;
import com.example.service.FollowService;
import com.example.vo.UserProfileVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class FollowController {

    @Autowired private FollowService followService;

    /** 关注/取消关注 */
    @PostMapping("/follow/{id}/toggle")
    public Result<Map<String, Object>> toggle(@PathVariable Long id, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        boolean followed = followService.toggle(id, userId);
        return Result.ok(Map.of("followed", followed));
    }

    /** 他人主页 */
    @GetMapping("/user/{id}/profile")
    public Result<UserProfileVO> getProfile(@PathVariable Long id, HttpServletRequest request) {
        Long currentUserId = tryGetUserId(request);
        return Result.ok(followService.getProfile(id, currentUserId));
    }

    /** 关注列表 */
    @GetMapping("/follow/following/{id}")
    public Result<List<Map<String, Object>>> getFollowing(@PathVariable Long id) {
        return Result.ok(followService.getFollowing(id));
    }

    /** 粉丝列表 */
    @GetMapping("/follow/followers/{id}")
    public Result<List<Map<String, Object>>> getFollowers(@PathVariable Long id) {
        return Result.ok(followService.getFollowers(id));
    }

    private Long tryGetUserId(HttpServletRequest request) {
        try { return (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR); }
        catch (Exception e) { return null; }
    }
}
