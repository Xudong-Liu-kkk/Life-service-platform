package com.example.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.common.BusinessException;
import com.example.dto.CouponCreateDTO;
import com.example.entity.Coupon;
import com.example.entity.UserCoupon;
import com.example.mapper.CouponMapper;
import com.example.mapper.UserCouponMapper;
import com.example.service.CouponService;
import com.example.vo.CouponVO;
import com.example.entity.Merchant;
import com.example.mapper.MerchantMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class CouponServiceImpl implements CouponService {

    @Autowired
    private CouponMapper couponMapper;

    @Autowired
    private UserCouponMapper userCouponMapper;

    @Autowired
    private MerchantMapper merchantMapper;

    @Override
    public CouponVO create(CouponCreateDTO dto, Long userId) {
        // 验证商家属于当前用户
        Merchant merchant = merchantMapper.selectById(dto.getMerchantId());
        if (merchant == null || !merchant.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权操作该商家");
        }

        Coupon coupon = new Coupon();
        coupon.setMerchantId(dto.getMerchantId());
        coupon.setTitle(dto.getTitle());
        coupon.setType(dto.getType());
        coupon.setDiscountValue(dto.getDiscountValue());
        coupon.setThreshold(dto.getThreshold() != null ? dto.getThreshold() : java.math.BigDecimal.ZERO);
        coupon.setOriginalPrice(dto.getOriginalPrice());
        coupon.setTotalQty(dto.getTotalQty() != null ? dto.getTotalQty() : -1);
        coupon.setSoldQty(0);
        coupon.setStartTime(dto.getStartTime());
        coupon.setEndTime(dto.getEndTime());
        coupon.setStatus(1); // 默认上架
        coupon.setDescription(dto.getDescription());

        couponMapper.insert(coupon);
        return buildCouponVO(coupon, null);
    }

    @Override
    public List<CouponVO> listByMerchant(Long merchantId, Long currentUserId) {
        List<Coupon> coupons = couponMapper.selectList(
                new LambdaQueryWrapper<Coupon>()
                        .eq(Coupon::getMerchantId, merchantId)
                        .eq(Coupon::getStatus, 1)
                        .orderByAsc(Coupon::getEndTime));
        return coupons.stream()
                .map(c -> buildCouponVO(c, isClaimed(c.getId(), currentUserId)))
                .collect(Collectors.toList());
    }

    private Boolean isClaimed(Long couponId, Long userId) {
        if (userId == null) return false;
        return userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getUserId, userId)
                .eq(UserCoupon::getCouponId, couponId)) > 0;
    }

    @Override
    @Transactional
    public void claim(Long couponId, Long userId) {
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null || coupon.getStatus() != 1) {
            throw new BusinessException("优惠券已下架");
        }
        if (coupon.getEndTime().isBefore(LocalDateTime.now())) {
            throw new BusinessException("优惠券已过期");
        }
        if (coupon.getTotalQty() != -1 && coupon.getSoldQty() >= coupon.getTotalQty()) {
            throw new BusinessException("优惠券已被抢光");
        }

        // 检查是否已领取过
        Long count = userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getUserId, userId)
                .eq(UserCoupon::getCouponId, couponId));
        if (count > 0) {
            throw new BusinessException("您已领取过该优惠券");
        }

        // 创建用户优惠券
        UserCoupon uc = new UserCoupon();
        uc.setUserId(userId);
        uc.setCouponId(couponId);
        uc.setStatus(0);
        uc.setCode(UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        userCouponMapper.insert(uc);

        // 增加已领数量
        coupon.setSoldQty(coupon.getSoldQty() + 1);
        couponMapper.updateById(coupon);
    }

    @Override
    public List<CouponVO> listMyCoupons(Long userId) {
        // 用户已领的优惠券 ID
        List<UserCoupon> myCoupons = userCouponMapper.selectList(
                new LambdaQueryWrapper<UserCoupon>()
                        .eq(UserCoupon::getUserId, userId)
                        .orderByDesc(UserCoupon::getCreatedAt));

        Set<Long> couponIds = myCoupons.stream()
                .map(UserCoupon::getCouponId)
                .collect(Collectors.toSet());

        if (couponIds.isEmpty()) return List.of();

        List<Coupon> coupons = couponMapper.selectBatchIds(couponIds);
        return coupons.stream()
                .map(c -> buildCouponVO(c, couponIds.contains(c.getId())))
                .collect(Collectors.toList());
    }

    @Override
    public void delete(Long couponId, Long userId) {
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null) {
            throw new BusinessException("优惠券不存在");
        }
        Merchant merchant = merchantMapper.selectById(coupon.getMerchantId());
        if (merchant == null || !merchant.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权删除该优惠券");
        }
        couponMapper.deleteById(couponId);
    }

    // ========== 内部方法 ==========

    private CouponVO buildCouponVO(Coupon c, Boolean claimed) {
        return CouponVO.builder()
                .id(c.getId())
                .merchantId(c.getMerchantId())
                .title(c.getTitle())
                .type(c.getType())
                .discountValue(c.getDiscountValue())
                .threshold(c.getThreshold())
                .originalPrice(c.getOriginalPrice())
                .totalQty(c.getTotalQty())
                .soldQty(c.getSoldQty())
                .startTime(c.getStartTime())
                .endTime(c.getEndTime())
                .status(c.getStatus())
                .description(c.getDescription())
                .claimed(claimed)
                .build();
    }
}
