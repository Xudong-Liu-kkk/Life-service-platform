package com.example.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
/**
 * 秒杀订单 MQ 消息体
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeckillOrderMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 订单 ID，由抢购接口使用 MP 雪花算法生成 */
    private Long orderId;

    /** 秒杀券 ID */
    private Long seckillCouponId;

    /** 用户 ID */
    private Long userId;
}
