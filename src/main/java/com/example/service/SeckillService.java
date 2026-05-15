package com.example.service;

import com.example.vo.SeckillResultVO;

/**
 * 秒杀抢购服务接口
 */
public interface SeckillService {

    /**
     * 秒杀抢购
     *
     * @param couponId 秒杀券的 coupon.id
     * @param userId   当前用户 ID
     * @return 抢购结果 VO
     */
    SeckillResultVO grab(Long couponId, Long userId);

    /**
     * 查询用户的秒杀订单列表
     */
    java.util.List<com.example.vo.SeckillOrderVO> listOrders(Long userId);

    /**
     * 模拟支付秒杀订单
     */
    String payOrder(Long orderId, Long userId);
}
