package com.example.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.Result;
import com.example.config.AuthInterceptor;
import com.example.dto.PostCreateDTO;
import com.example.service.PostService;
import com.example.vo.PostVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/post")
public class PostController {

    @Autowired private PostService postService;

    /** 发表笔记 */
    @PostMapping
    public Result<PostVO> create(@Valid @RequestBody PostCreateDTO dto,
                                  HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        return Result.ok("发表成功", postService.create(dto, userId));
    }

    /** 笔记流（公开，可选 userId 过滤某人笔记） */
    @GetMapping
    public Result<Page<PostVO>> feed(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Long userId,
            HttpServletRequest request) {
        Long currentUserId = tryGetUserId(request);
        return Result.ok(postService.feed(page, size, currentUserId, userId));
    }

    /** 笔记详情（公开，但传 userId 判断点赞状态） */
    @GetMapping("/{id}")
    public Result<PostVO> getDetail(@PathVariable Long id, HttpServletRequest request) {
        Long userId = tryGetUserId(request);
        return Result.ok(postService.getDetail(id, userId));
    }

    /** 我的笔记 */
    @GetMapping("/my")
    public Result<Page<PostVO>> listMyPosts(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        return Result.ok(postService.listMyPosts(userId, page, size));
    }

    /** 点赞/取消 */
    @PostMapping("/{id}/like")
    public Result<Map<String, Object>> toggleLike(@PathVariable Long id,
                                                   HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        boolean liked = postService.toggleLike(id, userId);
        return Result.ok(Map.of("liked", liked));
    }

    /** 删除笔记 */
    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable Long id, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        postService.delete(id, userId);
        return Result.ok("删除成功");
    }

    private Long tryGetUserId(HttpServletRequest request) {
        try {
            return (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        } catch (Exception e) { return null; }
    }
}
