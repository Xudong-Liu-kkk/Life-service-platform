package com.example.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.common.BusinessException;
import com.example.entity.Coupon;
import com.example.entity.Merchant;
import com.example.entity.SeckillOrder;
import com.example.entity.UserCoupon;
import com.example.mapper.CouponMapper;
import com.example.mapper.MerchantMapper;
import com.example.mapper.SeckillOrderMapper;
import com.example.mapper.UserCouponMapper;
import com.example.service.SeckillService;
import com.example.vo.SeckillOrderVO;
import com.example.vo.SeckillResultVO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 测试环境的秒杀服务：不连接 Redis/RabbitMQ，只用于验证订单状态机。
 */
@Profile("test")
@Service
public class TestSeckillServiceImpl implements SeckillService {

    private final SeckillOrderMapper seckillOrderMapper;
    private final CouponMapper couponMapper;
    private final MerchantMapper merchantMapper;
    private final UserCouponMapper userCouponMapper;

    public TestSeckillServiceImpl(SeckillOrderMapper seckillOrderMapper,
                                  CouponMapper couponMapper,
                                  MerchantMapper merchantMapper,
                                  UserCouponMapper userCouponMapper) {
        this.seckillOrderMapper = seckillOrderMapper;
        this.couponMapper = couponMapper;
        this.merchantMapper = merchantMapper;
        this.userCouponMapper = userCouponMapper;
    }

    @Override
    public SeckillResultVO grab(Long couponId, Long userId) {
        throw new BusinessException("测试环境不支持秒杀抢购");
    }

    @Override
    public List<SeckillOrderVO> listOrders(Long userId) {
        List<SeckillOrder> orders = seckillOrderMapper.selectList(
                new LambdaQueryWrapper<SeckillOrder>()
                        .eq(SeckillOrder::getUserId, userId)
                        .orderByDesc(SeckillOrder::getCreatedAt));
        if (orders.isEmpty()) return List.of();

        Set<Long> couponIds = orders.stream().map(SeckillOrder::getCouponId).collect(Collectors.toSet());
        Map<Long, Coupon> couponMap = couponMapper.selectBatchIds(couponIds).stream()
                .collect(Collectors.toMap(Coupon::getId, c -> c));
        Set<Long> merchantIds = couponMap.values().stream().map(Coupon::getMerchantId).collect(Collectors.toSet());
        Map<Long, String> merchantNameMap = merchantMapper.selectBatchIds(merchantIds).stream()
                .collect(Collectors.toMap(Merchant::getId, Merchant::getName));

        return orders.stream().map(o -> {
            Coupon c = couponMap.get(o.getCouponId());
            return SeckillOrderVO.builder()
                    .id(o.getId())
                    .couponId(o.getCouponId())
                    .couponTitle(c != null ? c.getTitle() : "")
                    .merchantName(c != null ? merchantNameMap.getOrDefault(c.getMerchantId(), "") : "")
                    .seckillPrice(o.getSeckillPrice())
                    .status(o.getStatus())
                    .createdAt(o.getCreatedAt())
                    .build();
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public String payOrder(Long orderId, Long userId) {
        SeckillOrder order = seckillOrderMapper.selectById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BusinessException("订单不存在");
        }

        int updated = seckillOrderMapper.update(null,
                new LambdaUpdateWrapper<SeckillOrder>()
                        .eq(SeckillOrder::getId, orderId)
                        .eq(SeckillOrder::getUserId, userId)
                        .eq(SeckillOrder::getStatus, 0)
                        .set(SeckillOrder::getStatus, 1));

        if (updated == 1) {
            UserCoupon uc = new UserCoupon();
            uc.setUserId(order.getUserId());
            uc.setCouponId(order.getCouponId());
            uc.setStatus(0);
            uc.setCode(UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
            userCouponMapper.insert(uc);
            return "支付成功";
        }

        SeckillOrder latest = seckillOrderMapper.selectById(orderId);
        if (latest == null || !latest.getUserId().equals(userId)) {
            throw new BusinessException("订单不存在");
        }
        if (latest.getStatus() == 1) return "订单已支付";
        if (latest.getStatus() == 3) return "订单已退款";
        if (latest.getStatus() == 2) {
            seckillOrderMapper.update(null,
                    new LambdaUpdateWrapper<SeckillOrder>()
                            .eq(SeckillOrder::getId, latest.getId())
                            .eq(SeckillOrder::getStatus, 2)
                            .set(SeckillOrder::getStatus, 3));
            return "订单已超时取消，已为你退款";
        }
        throw new BusinessException("订单状态异常，请稍后重试");
    }
}
