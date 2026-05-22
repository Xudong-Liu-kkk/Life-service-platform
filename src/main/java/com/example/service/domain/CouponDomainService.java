package com.example.service.domain;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.common.BusinessException;
import com.example.entity.Coupon;
import com.example.entity.UserCoupon;
import com.example.mapper.CouponMapper;
import com.example.mapper.UserCouponMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 优惠券领域服务，统一封装团购可用券规则和状态流转。
 */
@Service
public class CouponDomainService {

    @Autowired private CouponMapper couponMapper;
    @Autowired private UserCouponMapper userCouponMapper;

    public List<UserCoupon> findUsableCoupons(Long userId, Long merchantId, BigDecimal amount) {
        List<UserCoupon> userCoupons = userCouponMapper.selectList(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getUserId, userId)
                .eq(UserCoupon::getStatus, 0)
                .orderByAsc(UserCoupon::getId));
        if (userCoupons.isEmpty()) {
            return List.of();
        }

        Set<Long> couponIds = userCoupons.stream().map(UserCoupon::getCouponId).collect(Collectors.toSet());
        Map<Long, Coupon> couponMap = couponMapper.selectBatchIds(couponIds).stream()
                .collect(Collectors.toMap(Coupon::getId, item -> item));
        return userCoupons.stream()
                .filter(userCoupon -> isUsable(couponMap.get(userCoupon.getCouponId()), merchantId, amount))
                .collect(Collectors.toList());
    }

    public Coupon validateUsableCoupon(Long userCouponId, Long userId, Long merchantId, BigDecimal amount) {
        UserCoupon userCoupon = userCouponMapper.selectById(userCouponId);
        if (userCoupon == null || !userCoupon.getUserId().equals(userId) || userCoupon.getStatus() != 0) {
            throw new BusinessException("优惠券不可用");
        }

        Coupon coupon = couponMapper.selectById(userCoupon.getCouponId());
        if (!isUsable(coupon, merchantId, amount)) {
            throw new BusinessException("优惠券不可用");
        }
        return coupon;
    }

    public void consumeCoupon(Long userCouponId, Long userId) {
        if (userCouponId == null) {
            return;
        }
        int updated = userCouponMapper.update(null, new LambdaUpdateWrapper<UserCoupon>()
                .eq(UserCoupon::getId, userCouponId)
                .eq(UserCoupon::getUserId, userId)
                .eq(UserCoupon::getStatus, 0)
                .set(UserCoupon::getStatus, 1)
                .set(UserCoupon::getUsedAt, LocalDateTime.now()));
        if (updated != 1) {
            throw new BusinessException("优惠券状态变动，请重试");
        }
    }

    public void restoreCoupon(Long userCouponId, Long userId) {
        if (userCouponId == null) {
            return;
        }
        userCouponMapper.update(null, new LambdaUpdateWrapper<UserCoupon>()
                .eq(UserCoupon::getId, userCouponId)
                .eq(UserCoupon::getUserId, userId)
                .eq(UserCoupon::getStatus, 1)
                .set(UserCoupon::getStatus, 0)
                .set(UserCoupon::getUsedAt, null));
    }

    private boolean isUsable(Coupon coupon, Long merchantId, BigDecimal amount) {
        LocalDateTime now = LocalDateTime.now();
        BigDecimal threshold = coupon == null || coupon.getThreshold() == null
                ? BigDecimal.ZERO : coupon.getThreshold();
        return coupon != null
                && coupon.getMerchantId().equals(merchantId)
                && coupon.getStatus() == 1
                // 普通券和秒杀券都是可用于团购抵扣的优惠券资产。
                && coupon.getCouponType() != null
                && (coupon.getCouponType() == 0 || coupon.getCouponType() == 1)
                && !now.isBefore(coupon.getStartTime())
                && !now.isAfter(coupon.getEndTime())
                && amount.compareTo(threshold) >= 0;
    }
}
