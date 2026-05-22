package com.example.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 秒杀订单 VO
 */
@Data
@Builder
public class SeckillOrderVO {

    /** 订单 ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 优惠券 ID */
    private Long couponId;

    /** 优惠券标题 */
    private String couponTitle;

    /** 商家 ID */
    private Long merchantId;

    /** 商家名称 */
    private String merchantName;

    /** 秒杀价格 */
    private BigDecimal seckillPrice;

    /** 订单状态：0=待支付, 1=已支付, 2=已取消, 3=已退款 */
    private Integer status;

    /** 订单状态文案 */
    private String statusText;

    /** 到店核销码，当前使用订单号承载，避免额外改表 */
    private String verifyCode;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
