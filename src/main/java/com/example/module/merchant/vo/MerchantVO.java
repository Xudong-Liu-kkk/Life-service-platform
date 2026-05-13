package com.example.module.merchant.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商家视图对象
 */
@Data
@Builder
public class MerchantVO {

    /** 商家 ID */
    private Long id;

    /** 商家名称 */
    private String name;

    /** 所属分类 ID */
    private Long categoryId;

    /** 分类名称 */
    private String categoryName;

    /** 地址 */
    private String address;

    /** 联系电话 */
    private String phone;

    /** 营业时间 */
    private String businessHours;

    /** 商家简介 */
    private String description;

    /** 封面图片 URL */
    private String coverImage;

    /** 状态 */
    private Integer status;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
