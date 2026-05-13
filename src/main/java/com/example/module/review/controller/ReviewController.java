package com.example.module.review.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.Result;
import com.example.config.JwtAuthFilter;
import com.example.module.review.dto.ReviewCreateDTO;
import com.example.module.review.service.ReviewService;
import com.example.module.review.vo.ReviewVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * 评价控制器
 */
@RestController
@RequestMapping("/api/review")
public class ReviewController {

    @Autowired
    private ReviewService reviewService;

    /**
     * 发表评价
     */
    @PostMapping
    public Result<ReviewVO> create(@Valid @RequestBody ReviewCreateDTO dto,
                                   HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(JwtAuthFilter.USER_ID_ATTR);
        ReviewVO vo = reviewService.create(dto, userId);
        return Result.ok("评价发表成功", vo);
    }

    /**
     * 商家评价列表（公开）
     */
    @GetMapping
    public Result<Page<ReviewVO>> list(@RequestParam Long merchantId,
                                       @RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "10") int size) {
        Page<ReviewVO> result = reviewService.listByMerchant(merchantId, page, size);
        return Result.ok(result);
    }

    /**
     * 删除评价
     */
    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable Long id, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(JwtAuthFilter.USER_ID_ATTR);
        Integer role = (Integer) request.getAttribute(JwtAuthFilter.USER_ROLE_ATTR);
        reviewService.delete(id, userId, role);
        return Result.ok("删除成功");
    }
}
