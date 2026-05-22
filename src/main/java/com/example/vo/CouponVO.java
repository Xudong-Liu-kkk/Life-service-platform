package com.example.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券返回 VO —— 普通券和秒杀券共用
 * <p>
 * 秒杀券时 seckillInfo 不为 null，前端可据此区分展示
 * </p>
 */
@Data
@Builder
public class CouponVO {

    // ========== 基础字段 ==========
    private Long id;
    private Long merchantId;
    private String merchantName;
    private String title;
    /** 券类别：1=代金券, 2=折扣券 */
    private Integer type;
    /** 券类型：0=普通券, 1=秒杀券 */
    private Integer couponType;
    private BigDecimal discountValue;
    private BigDecimal threshold;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer status;
    private String description;

    /** 当前用户是否已领取 */
    private Boolean claimed;

    /** 用户优惠券 ID：订单选券时用于核销，普通券列表可为空 */
    private Long userCouponId;
    /** 用户持有券状态：0=待使用, 1=已使用；未领取时为空 */
    private Integer userCouponStatus;
    /** 用户实际使用时间，未使用时为空 */
    private LocalDateTime usedAt;

    // ========== 秒杀券专属信息（couponType=1 时有值） ==========

    /** 秒杀券详情，普通券时为 null */
    private SeckillInfoVO seckillInfo;

    @Data
    @Builder
    public static class SeckillInfoVO {
        /** 秒杀券 ID（seckill_coupon 表主键） */
        private Long seckillId;
        /** 秒杀价格 */
        private BigDecimal seckillPrice;
        /** 库存总量 */
        private Integer totalQty;
        /** MySQL 最终态剩余库存，压测后可直接和数据库 remaining_qty 对齐 */
        private Integer remainingQty;
        /** 已抢数量（实时从 user_coupon 统计） */
        private Integer soldQty;
        /** 秒杀开始时间 */
        private LocalDateTime startTime;
        /** 秒杀结束时间 */
        private LocalDateTime endTime;
        /** 状态：0=已结束, 1=进行中, 2=未开始 */
        private Integer status;
    }
}
