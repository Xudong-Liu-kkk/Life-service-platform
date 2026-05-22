package com.example.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 秒杀订单实体 —— 抢购成功后异步落库
 */
@Data
@TableName("seckill_order")
public class SeckillOrder {

    @TableId
    private Long id;

    /** 优惠券 ID */
    private Long couponId;

    /** 秒杀券 ID */
    private Long seckillCouponId;

    /** 用户 ID */
    private Long userId;

    /** 秒杀价格 */
    private BigDecimal seckillPrice;

    /** 状态：0=待支付, 1=已支付, 2=已取消, 3=已退款, 4=已使用 */
    private Integer status;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
