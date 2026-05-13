package com.example.module.review.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.module.review.dto.ReviewCreateDTO;
import com.example.module.review.vo.ReviewVO;

/**
 * 评价服务接口
 */
public interface ReviewService {

    /**
     * 发表评价
     */
    ReviewVO create(ReviewCreateDTO dto, Long userId);

    /**
     * 评价列表（按商家查询，分页）
     */
    Page<ReviewVO> listByMerchant(Long merchantId, int page, int size);

    /**
     * 删除评价（本人或管理员）
     */
    void delete(Long reviewId, Long userId, Integer role);
}
