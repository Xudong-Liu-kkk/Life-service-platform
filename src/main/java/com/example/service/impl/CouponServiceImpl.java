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
        // 先验证商家归属，再允许创建优惠券，避免给别人的商家挂券。
        Merchant merchant = merchantMapper.selectById(dto.getMerchantId());
        if (merchant == null || !merchant.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权操作该商家");
        }

        // 普通券和秒杀券先共用一条优惠券基础记录，差异信息再落到秒杀表。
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

        // 秒杀券在基础优惠券之外，再单独保存秒杀价格、库存和活动时间。
        SeckillCoupon seckill = null;
        if (dto.getCouponType() != null && dto.getCouponType() == 1) {
            if (dto.getSeckillPrice() == null || dto.getSeckillTotalQty() == null) {
                throw new BusinessException("秒杀券必须设置秒杀价格和库存");
            }
            seckill = new SeckillCoupon();
            seckill.setCouponId(coupon.getId());
            seckill.setSeckillPrice(dto.getSeckillPrice());
            seckill.setTotalQty(dto.getSeckillTotalQty());
            seckill.setRemainingQty(dto.getSeckillTotalQty());
            seckill.setStartTime(dto.getSeckillStartTime() != null ? dto.getSeckillStartTime() : dto.getStartTime());
            seckill.setEndTime(dto.getSeckillEndTime() != null ? dto.getSeckillEndTime() : dto.getEndTime());
            seckill.setStatus(calcSeckillStatus(seckill.getStartTime(), seckill.getEndTime()));
            seckillCouponMapper.insert(seckill);

            // 库存预热 + 秒杀信息写入 Redis，方便秒杀流程直接读缓存。
            if (seckillRedisService != null) {
                seckillRedisService.initStock(coupon.getId(), seckill.getTotalQty());
                seckillRedisService.initInfo(coupon.getId(), seckill);
            }
        }

        return buildCouponVO(coupon, seckill, null);
    }

    @Override
    public List<CouponVO> listByMerchant(Long merchantId, Long currentUserId) {
        // 列表页只展示上架券，未登录用户也能看，登录后再补“是否领取”状态。
        List<Coupon> coupons = couponMapper.selectList(
                new LambdaQueryWrapper<Coupon>()
                        .eq(Coupon::getMerchantId, merchantId)
                        .eq(Coupon::getStatus, 1)
                        .orderByAsc(Coupon::getEndTime));

        // 先批量查领取记录，避免在每张券上逐条查 user_coupon。
        Set<Long> claimedIds = getClaimedCouponIds(currentUserId);

        // 秒杀券信息批量取出，列表页一次性拼好展示字段。
        Set<Long> couponIds = coupons.stream().map(Coupon::getId).collect(Collectors.toSet());
        Map<Long, SeckillCoupon> seckillMap = couponIds.isEmpty() ? Map.of() :
                seckillCouponMapper.selectList(
                        new LambdaQueryWrapper<SeckillCoupon>()
                                .in(SeckillCoupon::getCouponId, couponIds))
                        .stream().collect(Collectors.toMap(SeckillCoupon::getCouponId, s -> s));
        Merchant merchant = merchantMapper.selectById(merchantId);

        return coupons.stream()
                .map(c -> buildCouponVO(c, seckillMap.get(c.getId()), claimedIds.contains(c.getId()),
                        merchant))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void claim(Long couponId, Long userId) {
        // 领取前先检查券本身是否有效。
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null || coupon.getStatus() != 1) {
            throw new BusinessException("优惠券已下架");
        }
        if (coupon.getEndTime().isBefore(LocalDateTime.now())) {
            throw new BusinessException("优惠券已过期");
        }

        // 防重复领取：同一个用户只能领一次同一张券。
        Long count = userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getUserId, userId)
                .eq(UserCoupon::getCouponId, couponId));
        if (count > 0) {
            throw new BusinessException("您已领取过该优惠券");
        }

        // 秒杀券除了优惠券状态，还要额外检查活动时间和库存。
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
            // 兼容旧的直接领取秒杀券入口：这里也要扣 MySQL 剩余库存，主秒杀入口则由 MQ 消费者扣减。
            if (seckillCouponMapper.decrementRemainingQty(seckill.getId()) != 1) {
                throw new BusinessException("秒杀券已被抢光");
            }
        }

        // 领取成功后落一条 user_coupon，后续支付、核销都靠它追踪状态。
        UserCoupon uc = new UserCoupon();
        uc.setUserId(userId);
        uc.setCouponId(couponId);
        uc.setStatus(0);
        uc.setCode(UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        userCouponMapper.insert(uc);
    }

    @Override
    public List<CouponVO> listMyCoupons(Long userId) {
        // 先拿我的领取记录，再把优惠券、商家、秒杀信息一次性批量补齐。
        List<UserCoupon> my = userCouponMapper.findByUserId(userId);
        if (my.isEmpty()) return List.of();

        Set<Long> ids = my.stream().map(UserCoupon::getCouponId).collect(Collectors.toSet());

        // 批量查询秒杀券信息。
        Map<Long, SeckillCoupon> seckillMap = seckillCouponMapper.selectList(
                new LambdaQueryWrapper<SeckillCoupon>()
                        .in(SeckillCoupon::getCouponId, ids))
                .stream().collect(Collectors.toMap(SeckillCoupon::getCouponId, s -> s));

        List<Coupon> coupons = couponMapper.selectBatchIds(ids);
        Set<Long> merchantIds = coupons.stream().map(Coupon::getMerchantId).collect(Collectors.toSet());
        Map<Long, Merchant> merchantMap = merchantIds.isEmpty() ? Map.of() :
                merchantMapper.selectBatchIds(merchantIds).stream()
                        .collect(Collectors.toMap(Merchant::getId, m -> m));

        Map<Long, UserCoupon> userCouponMap = my.stream()
                .collect(Collectors.toMap(UserCoupon::getCouponId, uc -> uc, (first, ignored) -> first));

        return coupons.stream()
                .map(c -> buildCouponVO(c, seckillMap.get(c.getId()), true,
                        merchantMap.get(c.getMerchantId()), userCouponMap.get(c.getId())))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void delete(Long couponId, Long userId) {
        // 删除优惠券前先确认归属，只有商家本人可以删。
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null) {
            throw new BusinessException("优惠券不存在");
        }
        Merchant merchant = merchantMapper.selectById(coupon.getMerchantId());
        if (merchant == null || !merchant.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权删除该优惠券");
        }
        // 秒杀券删除时要同步清理秒杀表和 Redis 里的库存/活动信息。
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

    /** 普通券详情直接根据 coupon + merchant 拼出展示对象。 */
    private CouponVO buildCouponVO(Coupon c, SeckillCoupon seckill, Boolean claimed) {
        return buildCouponVO(c, seckill, claimed, merchantMapper.selectById(c.getMerchantId()));
    }

    /** 列表页调用方可传入已批量查询好的商家，避免每张券都回表查一次商户。 */
    private CouponVO buildCouponVO(Coupon c, SeckillCoupon seckill, Boolean claimed, Merchant merchant) {
        return buildCouponVO(c, seckill, claimed, merchant, null);
    }

    /** 我的优惠券需要带上 user_coupon 状态，前端才能分待使用/已使用。 */
    private CouponVO buildCouponVO(Coupon c, SeckillCoupon seckill, Boolean claimed, Merchant merchant, UserCoupon userCoupon) {
        CouponVO.CouponVOBuilder builder = CouponVO.builder()
                .id(c.getId())
                .merchantId(c.getMerchantId())
                .merchantName(merchant == null ? "" : merchant.getName())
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

        if (userCoupon != null) {
            builder.userCouponId(userCoupon.getId())
                    .userCouponStatus(userCoupon.getStatus())
                    .usedAt(userCoupon.getUsedAt());
        }

        // 秒杀券：把活动信息一起塞进 VO，方便前端直接展示秒杀价格和库存。
        if (c.getCouponType() != null && c.getCouponType() == 1 && seckill != null) {
            // 秒杀库存有两套口径：totalQty 是总量，remainingQty 是 MQ 落库后的 MySQL 剩余量。
            int remainingQty = seckill.getRemainingQty() == null ? seckill.getTotalQty() : seckill.getRemainingQty();
            int soldQty = Math.max(0, seckill.getTotalQty() - remainingQty);
            builder.seckillInfo(SeckillInfoVO.builder()
                    .seckillId(seckill.getId())
                    .seckillPrice(seckill.getSeckillPrice())
                    .totalQty(seckill.getTotalQty())
                    .remainingQty(remainingQty)
                    .soldQty(soldQty)
                    .startTime(seckill.getStartTime())
                    .endTime(seckill.getEndTime())
                    .status(calcSeckillStatus(seckill.getStartTime(), seckill.getEndTime()))
                    .build());
        }

        return builder.build();
    }

    /** 根据时间计算秒杀状态。 */
    private int calcSeckillStatus(LocalDateTime start, LocalDateTime end) {
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(start)) return 2;  // 未开始
        if (now.isAfter(end)) return 0;     // 已结束
        return 1;                            // 进行中
    }

    /** 获取用户已领取的优惠券 ID 集合，供列表页快速标记领取状态。 */
    private Set<Long> getClaimedCouponIds(Long userId) {
        if (userId == null) return Set.of();
        return userCouponMapper.findByUserId(userId).stream()
                .map(UserCoupon::getCouponId)
                .collect(Collectors.toSet());
    }
}
