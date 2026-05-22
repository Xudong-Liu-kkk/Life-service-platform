package com.example.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalTime;

@Data
public class MerchantCreateDTO {

    @NotBlank(message = "商家名称不能为空")
    private String name;

    @NotNull(message = "请选择分类")
    private Long categoryId;

    @NotBlank(message = "地址不能为空")
    private String address;

    @NotBlank(message = "联系电话不能为空")
    private String phone;

    /** 营业开始时间 */
    private LocalTime openingTime;

    /** 营业结束时间 */
    private LocalTime closingTime;

    private String description;

    @NotBlank(message = "请上传封面图片")
    private String coverImage;

    /** 纬度 */
    @NotNull(message = "请选择商家位置")
    private java.math.BigDecimal latitude;

    /** 经度 */
    @NotNull(message = "请选择商家位置")
    private java.math.BigDecimal longitude;
}
