package com.example.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("group_package_order")
public class GroupPackageOrder extends BaseEntity {

    @TableId
    private Long id;

    private Long packageId;
    private Long merchantId;
    private Long userId;
    private Long userCouponId;
    private BigDecimal packageAmount;
    private BigDecimal discountAmount;
    private BigDecimal payAmount;
    /** 0=待支付, 1=已支付, 2=已取消, 3=已退款, 4=已使用 */
    private Integer status;
}
