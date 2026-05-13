package com.example.module.coupon.service;

import com.example.module.coupon.dto.CouponCreateDTO;
import com.example.module.coupon.vo.CouponVO;

import java.util.List;

public interface CouponService {

    /** 商家创建优惠券 */
    CouponVO create(CouponCreateDTO dto, Long userId);

    /** 商家优惠券列表 */
    List<CouponVO> listByMerchant(Long merchantId);

    /** 用户领取优惠券 */
    void claim(Long couponId, Long userId);

    /** 我的优惠券 */
    List<CouponVO> listMyCoupons(Long userId);

    /** 删除优惠券 */
    void delete(Long couponId, Long userId);
}
