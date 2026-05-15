package com.example.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 创建优惠券 DTO
 * <p>
 * 当 couponType=1（秒杀券）时，秒杀相关字段（seckillPrice, seckillTotalQty,
 * seckillStartTime, seckillEndTime）为必填
 * </p>
 */
@Data
public class CouponCreateDTO {

    @NotNull(message = "商家ID不能为空")
    private Long merchantId;

    @NotBlank(message = "标题不能为空")
    private String title;

    /** 券类别：1=代金券, 2=折扣券 */
    @NotNull(message = "券类别不能为空")
    private Integer type;

    /** 券类型：0=普通券, 1=秒杀券 */
    @NotNull(message = "券类型不能为空")
    private Integer couponType;

    @NotNull(message = "优惠值不能为空")
    private BigDecimal discountValue;

    /** 满减门槛（0=无门槛） */
    private BigDecimal threshold;

    @NotNull(message = "开始时间不能为空")
    private LocalDateTime startTime;

    @NotNull(message = "结束时间不能为空")
    private LocalDateTime endTime;

    private String description;

    // ========== 秒杀券专属字段（couponType=1 时必填） ==========

    /** 秒杀价格 */
    private BigDecimal seckillPrice;

    /** 秒杀库存总量 */
    private Integer seckillTotalQty;

    /** 秒杀开始时间 */
    private LocalDateTime seckillStartTime;

    /** 秒杀结束时间 */
    private LocalDateTime seckillEndTime;
}
