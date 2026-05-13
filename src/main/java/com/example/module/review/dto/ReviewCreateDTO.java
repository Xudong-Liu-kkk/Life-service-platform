package com.example.module.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 发表评价请求参数
 */
@Data
public class ReviewCreateDTO {

    /** 商家 ID */
    @NotNull(message = "商家ID不能为空")
    private Long merchantId;

    /** 评分（1~5） */
    @NotNull(message = "请打分")
    @Min(value = 1, message = "最低1星")
    @Max(value = 5, message = "最高5星")
    private Integer rating;

    /** 评价内容 */
    private String content;

    /** 图片 URL 列表（JSON 数组字符串） */
    private String images;
}
