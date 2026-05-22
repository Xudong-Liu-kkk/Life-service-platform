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
     * 查询商家的秒杀券购买订单。秒杀券只作为优惠券资产，不进入到店核销列表。
     */
    java.util.List<com.example.vo.SeckillOrderVO> listMerchantOrders(Long merchantId, Long userId);

    /**
     * 模拟支付秒杀订单
     */
    String payOrder(Long orderId, Long userId);

    /**
     * 秒杀券不支持到店核销；保留方法用于兼容旧入口并返回业务错误。
     */
    com.example.vo.SeckillOrderVO verifyOrderByCode(String verifyCode, Long userId);
}
