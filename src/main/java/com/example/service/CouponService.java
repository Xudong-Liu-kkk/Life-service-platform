package com.example.service;

import com.example.dto.CouponCreateDTO;
import com.example.vo.CouponVO;

import java.util.List;

/**
 * 优惠券服务接口 —— 支持普通券和秒杀券
 */
public interface CouponService {

    /** 商家创建优惠券（普通券/秒杀券） */
    CouponVO create(CouponCreateDTO dto, Long userId);

    /** 商家优惠券列表（传 userId 判断领取状态，null=未登录） */
    List<CouponVO> listByMerchant(Long merchantId, Long currentUserId);

    /** 用户领取/抢购优惠券 */
    void claim(Long couponId, Long userId);

    /** 我的优惠券 */
    List<CouponVO> listMyCoupons(Long userId);

    /** 删除优惠券 */
    void delete(Long couponId, Long userId);
}
