package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wallet_transaction")
public class WalletTransaction extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long walletId;
    private Long userId;
    /** 1=充值, 2=支付, 3=退款 */
    private Integer type;
    private BigDecimal amount;
    private BigDecimal balanceAfter;
    private Long orderId;
    private String remark;
}
