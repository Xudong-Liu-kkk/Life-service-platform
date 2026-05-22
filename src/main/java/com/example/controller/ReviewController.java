package com.example.controller;
import com.example.common.UserContext;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.Result;
import com.example.dto.ReviewCreateDTO;
import com.example.service.ReviewService;
import com.example.vo.ReviewVO;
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
     * 发表评价，只有消费并核销后的用户才能进到服务层校验。
     */
    @PostMapping
    public Result<ReviewVO> create(@Valid @RequestBody ReviewCreateDTO dto,
                                   HttpServletRequest request) {
        Long userId = UserContext.getUserId();
        ReviewVO vo = reviewService.create(dto, userId);
        return Result.ok("评价发表成功", vo);
    }

    /**
     * 商家评价列表，公开展示给所有人。
     */
    @GetMapping
    public Result<Page<ReviewVO>> list(@RequestParam Long merchantId,
                                       @RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "10") int size) {
        Page<ReviewVO> result = reviewService.listByMerchant(merchantId, page, size);
        return Result.ok(result);
    }

    /**
     * 删除评价，权限判断交给服务层统一处理。
     */
    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable Long id, HttpServletRequest request) {
        Long userId = UserContext.getUserId();
        Integer role = UserContext.getRole();
        reviewService.delete(id, userId, role);
        return Result.ok("删除成功");
    }
}
