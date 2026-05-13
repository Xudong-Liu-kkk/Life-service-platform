package com.example.module.coupon.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
public class CouponVO {

    private Long id;
    private Long merchantId;
    private String title;
    private Integer type;
    private BigDecimal discountValue;
    private BigDecimal threshold;
    private BigDecimal originalPrice;
    private Integer totalQty;
    private Integer soldQty;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer status;
    private String description;

    /** 是否已领取 */
    private Boolean claimed;
}
