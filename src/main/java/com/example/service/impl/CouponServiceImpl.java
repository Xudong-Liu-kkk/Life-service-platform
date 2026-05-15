package com.example.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.common.BusinessException;
import com.example.dto.CouponCreateDTO;
import com.example.entity.Coupon;
import com.example.entity.SeckillCoupon;
import com.example.entity.UserCoupon;
import com.example.mapper.CouponMapper;
import com.example.mapper.SeckillCouponMapper;
import com.example.mapper.UserCouponMapper;
import com.example.service.CouponService;
import com.example.vo.CouponVO;
import com.example.vo.CouponVO.SeckillInfoVO;
import com.example.entity.Merchant;
import com.example.mapper.MerchantMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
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
    private SeckillCouponMapper seckillCouponMapper;

    @Autowired
    private MerchantMapper merchantMapper;

    /** 测试环境无 Redis 时为 null，需判空 */
    @Autowired(required = false)
    private com.example.common.SeckillRedisService seckillRedisService;

    @Override
    @Transactional
    public CouponVO create(CouponCreateDTO dto, Long userId) {
        // 验证商家属于当前用户
        Merchant merchant = merchantMapper.selectById(dto.getMerchantId());
        if (merchant == null || !merchant.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权操作该商家");
        }

        // 创建优惠券基础记录
        Coupon coupon = new Coupon();
        coupon.setMerchantId(dto.getMerchantId());
        coupon.setTitle(dto.getTitle());
        coupon.setType(dto.getType());
        coupon.setCouponType(dto.getCouponType());
        coupon.setDiscountValue(dto.getDiscountValue());
        coupon.setThreshold(dto.getThreshold() != null ? dto.getThreshold() : java.math.BigDecimal.ZERO);
        coupon.setStartTime(dto.getStartTime());
        coupon.setEndTime(dto.getEndTime());
        coupon.setStatus(1);
        coupon.setDescription(dto.getDescription());
        couponMapper.insert(coupon);

        // 如果是秒杀券，创建秒杀记录
        SeckillCoupon seckill = null;
        if (dto.getCouponType() != null && dto.getCouponType() == 1) {
            if (dto.getSeckillPrice() == null || dto.getSeckillTotalQty() == null) {
                throw new BusinessException("秒杀券必须设置秒杀价格和库存");
            }
            seckill = new SeckillCoupon();
            seckill.setCouponId(coupon.getId());
            seckill.setSeckillPrice(dto.getSeckillPrice());
            seckill.setTotalQty(dto.getSeckillTotalQty());
            seckill.setStartTime(dto.getSeckillStartTime() != null ? dto.getSeckillStartTime() : dto.getStartTime());
            seckill.setEndTime(dto.getSeckillEndTime() != null ? dto.getSeckillEndTime() : dto.getEndTime());
            seckill.setStatus(calcSeckillStatus(seckill.getStartTime(), seckill.getEndTime()));
            seckillCouponMapper.insert(seckill);

            // 库存预热 + 秒杀信息写入 Redis
            if (seckillRedisService != null) {
                seckillRedisService.initStock(coupon.getId(), seckill.getTotalQty());
                seckillRedisService.initInfo(coupon.getId(), seckill);
            }
        }

        return buildCouponVO(coupon, seckill, null);
    }

    @Override
    public List<CouponVO> listByMerchant(Long merchantId, Long currentUserId) {
        // 查询该商家所有上架优惠券
        List<Coupon> coupons = couponMapper.selectList(
                new LambdaQueryWrapper<Coupon>()
                        .eq(Coupon::getMerchantId, merchantId)
                        .eq(Coupon::getStatus, 1)
                        .orderByAsc(Coupon::getEndTime));

        // 批量查询当前用户的领取记录
        Set<Long> claimedIds = getClaimedCouponIds(currentUserId);

        // 批量查询秒杀券信息
        Set<Long> couponIds = coupons.stream().map(Coupon::getId).collect(Collectors.toSet());
        Map<Long, SeckillCoupon> seckillMap = couponIds.isEmpty() ? Map.of() :
                seckillCouponMapper.selectList(
                        new LambdaQueryWrapper<SeckillCoupon>()
                                .in(SeckillCoupon::getCouponId, couponIds))
                        .stream().collect(Collectors.toMap(SeckillCoupon::getCouponId, s -> s));

        return coupons.stream()
                .map(c -> buildCouponVO(c, seckillMap.get(c.getId()), claimedIds.contains(c.getId())))
                .collect(Collectors.toList());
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

        // 检查是否已领取过
        Long count = userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getUserId, userId)
                .eq(UserCoupon::getCouponId, couponId));
        if (count > 0) {
            throw new BusinessException("您已领取过该优惠券");
        }

        // 秒杀券：检查秒杀状态和库存
        if (coupon.getCouponType() != null && coupon.getCouponType() == 1) {
            SeckillCoupon seckill = seckillCouponMapper.selectOne(
                    new LambdaQueryWrapper<SeckillCoupon>()
                            .eq(SeckillCoupon::getCouponId, couponId));
            if (seckill == null) {
                throw new BusinessException("秒杀活动不存在");
            }
            if (seckill.getStatus() != 1) {
                throw new BusinessException(seckill.getStatus() == 2 ? "秒杀还未开始" : "秒杀已结束");
            }
            if (LocalDateTime.now().isBefore(seckill.getStartTime())) {
                throw new BusinessException("秒杀还未开始");
            }
            if (LocalDateTime.now().isAfter(seckill.getEndTime())) {
                throw new BusinessException("秒杀已结束");
            }
            // 库存校验：已抢数量 = COUNT(user_coupon WHERE coupon_id = ?)
            Long soldCount = userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>()
                    .eq(UserCoupon::getCouponId, couponId));
            if (soldCount >= seckill.getTotalQty()) {
                throw new BusinessException("秒杀券已被抢光");
            }
        }

        // 创建用户优惠券记录
        UserCoupon uc = new UserCoupon();
        uc.setUserId(userId);
        uc.setCouponId(couponId);
        uc.setStatus(0);
        uc.setCode(UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        userCouponMapper.insert(uc);
    }

    @Override
    public List<CouponVO> listMyCoupons(Long userId) {
        List<UserCoupon> my = userCouponMapper.findByUserId(userId);
        if (my.isEmpty()) return List.of();

        Set<Long> ids = my.stream().map(UserCoupon::getCouponId).collect(Collectors.toSet());

        // 批量查询秒杀券信息
        Map<Long, SeckillCoupon> seckillMap = seckillCouponMapper.selectList(
                new LambdaQueryWrapper<SeckillCoupon>()
                        .in(SeckillCoupon::getCouponId, ids))
                .stream().collect(Collectors.toMap(SeckillCoupon::getCouponId, s -> s));

        return couponMapper.selectBatchIds(ids).stream()
                .map(c -> buildCouponVO(c, seckillMap.get(c.getId()), true))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void delete(Long couponId, Long userId) {
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null) {
            throw new BusinessException("优惠券不存在");
        }
        Merchant merchant = merchantMapper.selectById(coupon.getMerchantId());
        if (merchant == null || !merchant.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权删除该优惠券");
        }
        // 同时删除关联的秒杀记录 + Redis 缓存
        if (coupon.getCouponType() != null && coupon.getCouponType() == 1) {
            if (seckillRedisService != null) {
                seckillRedisService.clearAll(couponId);
            }
        }
        seckillCouponMapper.delete(new LambdaQueryWrapper<SeckillCoupon>()
                .eq(SeckillCoupon::getCouponId, couponId));
        couponMapper.deleteById(couponId);
    }

    // ========== 内部方法 ==========

    /** 构建 CouponVO，包含秒杀信息 */
    private CouponVO buildCouponVO(Coupon c, SeckillCoupon seckill, Boolean claimed) {
        CouponVO.CouponVOBuilder builder = CouponVO.builder()
                .id(c.getId())
                .merchantId(c.getMerchantId())
                .title(c.getTitle())
                .type(c.getType())
                .couponType(c.getCouponType())
                .discountValue(c.getDiscountValue())
                .threshold(c.getThreshold())
                .startTime(c.getStartTime())
                .endTime(c.getEndTime())
                .status(c.getStatus())
                .description(c.getDescription())
                .claimed(claimed);

        // 秒杀券：构建秒杀信息
        if (c.getCouponType() != null && c.getCouponType() == 1 && seckill != null) {
            // 实时统计已抢数量
            Long soldQty = userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>()
                    .eq(UserCoupon::getCouponId, c.getId()));
            builder.seckillInfo(SeckillInfoVO.builder()
                    .seckillId(seckill.getId())
                    .seckillPrice(seckill.getSeckillPrice())
                    .totalQty(seckill.getTotalQty())
                    .soldQty(soldQty.intValue())
                    .startTime(seckill.getStartTime())
                    .endTime(seckill.getEndTime())
                    .status(calcSeckillStatus(seckill.getStartTime(), seckill.getEndTime()))
                    .build());
        }

        return builder.build();
    }

    /** 根据时间计算秒杀状态 */
    private int calcSeckillStatus(LocalDateTime start, LocalDateTime end) {
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(start)) return 2;  // 未开始
        if (now.isAfter(end)) return 0;     // 已结束
        return 1;                            // 进行中
    }

    /** 获取用户已领取的优惠券 ID 集合 */
    private Set<Long> getClaimedCouponIds(Long userId) {
        if (userId == null) return Set.of();
        return userCouponMapper.findByUserId(userId).stream()
                .map(UserCoupon::getCouponId)
                .collect(Collectors.toSet());
    }
}
