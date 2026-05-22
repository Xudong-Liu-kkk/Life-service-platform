package com.example.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
public class GroupPackageOrderVO {
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private Long packageId;
    private String packageTitle;
    private Long merchantId;
    private String merchantName;
    private Long userCouponId;
    private String couponTitle;
    private BigDecimal packageAmount;
    private BigDecimal discountAmount;
    private BigDecimal payAmount;
    private Integer status;
    private String statusText;
    private String verifyCode;
    private LocalDateTime createdAt;
}
