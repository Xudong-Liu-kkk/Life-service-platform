package com.example.module.coupon.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券/团购实体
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

    /** 类型：1=代金券, 2=折扣券, 3=团购套餐 */
    private Integer type;

    /** 优惠面值/折扣率/团购价 */
    private BigDecimal discountValue;

    /** 满减门槛 */
    private BigDecimal threshold;

    /** 原价 */
    private BigDecimal originalPrice;

    /** 总数量（-1=不限量） */
    private Integer totalQty;

    /** 已领/已售数量 */
    private Integer soldQty;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /** 状态：0=已下架, 1=上架中 */
    private Integer status;

    /** 使用说明 */
    private String description;
}
