package com.example.module.review.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.BusinessException;
import com.example.module.review.dto.ReviewCreateDTO;
import com.example.module.review.entity.Review;
import com.example.module.review.mapper.ReviewMapper;
import com.example.module.review.service.ReviewService;
import com.example.module.review.vo.ReviewVO;
import com.example.module.user.entity.User;
import com.example.module.user.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.stream.Collectors;

/**
 * 评价服务实现
 */
@Service
public class ReviewServiceImpl implements ReviewService {

    @Autowired
    private ReviewMapper reviewMapper;

    @Autowired
    private UserMapper userMapper;

    @Override
    public ReviewVO create(ReviewCreateDTO dto, Long userId) {
        Review review = new Review();
        review.setUserId(userId);
        review.setMerchantId(dto.getMerchantId());
        review.setRating(dto.getRating());
        review.setContent(dto.getContent());
        review.setImages(dto.getImages());

        reviewMapper.insert(review);
        return buildReviewVO(review);
    }

    @Override
    public Page<ReviewVO> listByMerchant(Long merchantId, int page, int size) {
        LambdaQueryWrapper<Review> wrapper = new LambdaQueryWrapper<Review>()
                .eq(Review::getMerchantId, merchantId)
                .orderByDesc(Review::getCreatedAt);

        Page<Review> reviewPage = reviewMapper.selectPage(new Page<>(page, size), wrapper);

        Page<ReviewVO> voPage = new Page<>(page, size, reviewPage.getTotal());
        voPage.setRecords(reviewPage.getRecords().stream()
                .map(this::buildReviewVO)
                .collect(Collectors.toList()));
        return voPage;
    }

    @Override
    public void delete(Long reviewId, Long userId, Integer role) {
        Review review = reviewMapper.selectById(reviewId);
        if (review == null) {
            throw new BusinessException("评价不存在");
        }
        // 只有本人或管理员可以删除
        if (!review.getUserId().equals(userId) && (role == null || role != 2)) {
            throw new BusinessException(403, "无权删除该评价");
        }
        reviewMapper.deleteById(reviewId);
    }

    // ========== 内部方法 ==========

    private ReviewVO buildReviewVO(Review review) {
        String userName = "匿名用户";
        if (review.getUserId() != null) {
            User user = userMapper.selectById(review.getUserId());
            if (user != null) {
                // 手机号脱敏：138****0001
                userName = user.getPhone().replaceAll("(\\d{3})\\d{4}(\\d{4})", "$1****$2");
            }
        }

        return ReviewVO.builder()
                .id(review.getId())
                .merchantId(review.getMerchantId())
                .userId(review.getUserId())
                .userName(userName)
                .rating(review.getRating())
                .content(review.getContent())
                .images(review.getImages())
                .createdAt(review.getCreatedAt())
                .build();
    }
}
