package com.example.module.review.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 评价实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("review")
public class Review extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 评价用户 ID */
    private Long userId;

    /** 被评价商家 ID */
    private Long merchantId;

    /** 评分（1~5） */
    private Integer rating;

    /** 评价内容 */
    private String content;

    /** 图片 URL 列表（JSON 数组） */
    private String images;
}
