package com.example.module.review.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评价视图对象
 */
@Data
@Builder
public class ReviewVO {

    /** 评价 ID */
    private Long id;

    /** 商家 ID */
    private Long merchantId;

    /** 评价用户 ID */
    private Long userId;

    /** 用户名（脱敏手机号） */
    private String userName;

    /** 评分（1~5） */
    private Integer rating;

    /** 评价内容 */
    private String content;

    /** 评价图片 */
    private String images;

    /** 评价时间 */
    private LocalDateTime createdAt;
}
