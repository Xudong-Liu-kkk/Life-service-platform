package com.example.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 秒杀抢购结果 VO
 */
@Data
@Builder
public class SeckillResultVO {

    /** 结果码：0=成功, 1=库存不足, 2=重复抢购, 3=秒杀未开始, 4=秒杀已结束 */
    private Integer code;

    /** 提示信息 */
    private String message;

    /** 优惠券 ID（成功时返回） */
    private Long couponId;

    /** 订单 ID（成功时返回） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderId;

    /** 秒杀价格（成功时返回） */
    private BigDecimal seckillPrice;
}
