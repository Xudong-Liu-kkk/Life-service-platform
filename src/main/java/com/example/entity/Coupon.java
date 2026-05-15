package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券实体 —— 支持普通券和秒杀券
 * <p>
 * couponType: 0=普通券（不限量，直接领取）, 1=秒杀券（限量，关联 seckill_coupon 表）
 * type: 1=代金券, 2=折扣券（券的面值类别）
 * </p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("coupon")
public class Coupon extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属商家 ID */
    private Long merchantId;

    /** 标题 */
    private String title;

    /** 券类别：1=代金券, 2=折扣券 */
    private Integer type;

    /** 券类型：0=普通券, 1=秒杀券 */
    private Integer couponType;

    /** 优惠面值 / 折扣率 */
    private BigDecimal discountValue;

    /** 满减门槛 */
    private BigDecimal threshold;

    /** 有效期开始 */
    private LocalDateTime startTime;

    /** 有效期结束 */
    private LocalDateTime endTime;

    /** 状态：0=已下架, 1=上架中 */
    private Integer status;

    /** 使用说明 */
    private String description;
}
