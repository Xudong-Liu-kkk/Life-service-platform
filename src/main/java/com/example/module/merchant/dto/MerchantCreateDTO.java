package com.example.module.merchant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 商家入驻请求参数
 */
@Data
public class MerchantCreateDTO {

    /** 商家名称 */
    @NotBlank(message = "商家名称不能为空")
    private String name;

    /** 所属分类 ID */
    @NotNull(message = "请选择分类")
    private Long categoryId;

    /** 地址 */
    @NotBlank(message = "地址不能为空")
    private String address;

    /** 联系电话 */
    @NotBlank(message = "联系电话不能为空")
    private String phone;

    /** 营业时间 */
    private String businessHours;

    /** 商家简介 */
    private String description;

    /** 封面图片 URL */
    private String coverImage;
}
