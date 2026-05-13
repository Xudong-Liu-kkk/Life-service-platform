package com.example.module.coupon.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CouponCreateDTO {

    @NotNull(message = "商家ID不能为空")
    private Long merchantId;

    @NotBlank(message = "标题不能为空")
    private String title;

    @NotNull(message = "类型不能为空")
    private Integer type;

    @NotNull(message = "优惠值不能为空")
    private BigDecimal discountValue;

    private BigDecimal threshold;

    private BigDecimal originalPrice;

    private Integer totalQty;

    @NotNull(message = "开始时间不能为空")
    private LocalDateTime startTime;

    @NotNull(message = "结束时间不能为空")
    private LocalDateTime endTime;

    private String description;
}
