package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 秒杀券实体 —— 关联 coupon 表，管理限时限量抢购
 * <p>
 * 已抢数量不冗余存储，通过 COUNT(user_coupon WHERE coupon_id = ?) 实时计算
 * </p>
 */
@Data
@TableName("seckill_coupon")
public class SeckillCoupon {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联的优惠券 ID（coupon 表） */
    private Long couponId;

    /** 秒杀价格 */
    private BigDecimal seckillPrice;

    /** 秒杀库存总量 */
    private Integer totalQty;

    /** 秒杀开始时间 */
    private LocalDateTime startTime;

    /** 秒杀结束时间 */
    private LocalDateTime endTime;

    /** 状态：0=已结束, 1=进行中, 2=未开始 */
    private Integer status;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
