package com.example.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.BusinessException;
import com.example.dto.ReviewCreateDTO;
import com.example.entity.GroupPackageOrder;
import com.example.entity.Merchant;
import com.example.entity.Review;
import com.example.enums.OrderStatus;
import com.example.mapper.GroupPackageOrderMapper;
import com.example.mapper.MerchantMapper;
import com.example.mapper.ReviewMapper;
import com.example.service.ReviewService;
import com.example.vo.ReviewVO;
import com.example.entity.User;
import com.example.mapper.UserMapper;
import com.example.service.domain.MerchantSyncEventPublisher;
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

    @Autowired
    private GroupPackageOrderMapper groupPackageOrderMapper;

    @Autowired
    private MerchantMapper merchantMapper;

    @Autowired(required = false)
    private MerchantServiceImpl merchantServiceImpl;

    @Autowired(required = false)
    private MerchantSyncEventPublisher merchantSyncEventPublisher;

    @Override
    public ReviewVO create(ReviewCreateDTO dto, Long userId) {
        // 只有消费并被核销后才能评价，防止“没到店先打分”。
        if (!hasUsedOrderForMerchant(userId, dto.getMerchantId())) {
            throw new BusinessException("消费并核销后才能评价");
        }

        Review review = new Review();
        review.setUserId(userId);
        review.setMerchantId(dto.getMerchantId());
        review.setRating(dto.getRating());
        review.setContent(dto.getContent());
        review.setImages(dto.getImages());

        reviewMapper.insert(review);
        syncMerchantSearchIndex(review.getMerchantId());
        return buildReviewVO(review);
    }

    @Override
    public Page<ReviewVO> listByMerchant(Long merchantId, int page, int size) {
        // 评价列表只按商户过滤，按时间倒序展示最新反馈。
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
        // 删除权限只给本人和管理员，避免普通用户乱删别人评价。
        Review review = reviewMapper.selectById(reviewId);
        if (review == null) {
            throw new BusinessException("评价不存在");
        }
        // 只有本人或管理员可以删除
        if (!review.getUserId().equals(userId) && (role == null || role != 2)) {
            throw new BusinessException(403, "无权删除该评价");
        }
        reviewMapper.deleteById(reviewId);
        syncMerchantSearchIndex(review.getMerchantId());
    }

    // ========== 内部方法 ==========

    private boolean hasUsedOrderForMerchant(Long userId, Long merchantId) {
        // 只有团购订单被商家核销后才代表真实到店消费；秒杀券只是下单时的优惠工具。
        Long count = groupPackageOrderMapper.selectCount(new LambdaQueryWrapper<GroupPackageOrder>()
                .eq(GroupPackageOrder::getUserId, userId)
                .eq(GroupPackageOrder::getMerchantId, merchantId)
                .eq(GroupPackageOrder::getStatus, OrderStatus.USED.getCode()));
        return count != null && count > 0;
    }

    private void syncMerchantSearchIndex(Long merchantId) {
        Merchant merchant = merchantId == null ? null : merchantMapper.selectById(merchantId);
        if (merchant != null) {
            // 评价变化会影响商户评分展示，所以详情缓存和搜索索引都要一起刷新。
            if (merchantServiceImpl != null) {
                merchantServiceImpl.evictMerchantCaches(merchantId);
            }
            if (merchantSyncEventPublisher != null) {
                merchantSyncEventPublisher.publishUpsert(merchantId);
            }
        }
    }

    private ReviewVO buildReviewVO(Review review) {
        String userName = "匿名用户";
        if (review.getUserId() != null) {
            User user = userMapper.selectById(review.getUserId());
            if (user != null) {
                // 手机号脱敏后展示，避免把真实联系方式直接暴露给前端。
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
