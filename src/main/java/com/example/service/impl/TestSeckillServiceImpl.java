package com.example.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.common.BusinessException;
import com.example.entity.Coupon;
import com.example.entity.Merchant;
import com.example.entity.SeckillOrder;
import com.example.entity.UserCoupon;
import com.example.enums.OrderStatus;
import com.example.mapper.CouponMapper;
import com.example.mapper.MerchantMapper;
import com.example.mapper.SeckillOrderMapper;
import com.example.mapper.UserCouponMapper;
import com.example.service.SeckillService;
import com.example.service.domain.WalletDomainService;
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
    private final WalletDomainService walletDomainService;

    public TestSeckillServiceImpl(SeckillOrderMapper seckillOrderMapper,
                                  CouponMapper couponMapper,
                                  MerchantMapper merchantMapper,
                                  UserCouponMapper userCouponMapper,
                                  WalletDomainService walletDomainService) {
        this.seckillOrderMapper = seckillOrderMapper;
        this.couponMapper = couponMapper;
        this.merchantMapper = merchantMapper;
        this.userCouponMapper = userCouponMapper;
        this.walletDomainService = walletDomainService;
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
        return buildOrderVOList(orders);
    }

    @Override
    public List<SeckillOrderVO> listMerchantOrders(Long merchantId, Long userId) {
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null || !merchant.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权查看该商家订单");
        }
        // 秒杀券属于优惠券资产，不进入商家到店核销订单列表。
        return List.of();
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
                        .eq(SeckillOrder::getStatus, OrderStatus.PENDING.getCode())
                        .set(SeckillOrder::getStatus, OrderStatus.PAID.getCode()));

        if (updated == 1) {
            walletDomainService.debit(order.getUserId(), order.getId(), order.getSeckillPrice(), "秒杀订单支付");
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
        if (OrderStatus.PAID.is(latest.getStatus())) return "订单已支付";
        if (OrderStatus.REFUNDED.is(latest.getStatus())) return "订单已退款";
        if (OrderStatus.CANCELLED.is(latest.getStatus())) {
            seckillOrderMapper.update(null,
                    new LambdaUpdateWrapper<SeckillOrder>()
                            .eq(SeckillOrder::getId, latest.getId())
                            .eq(SeckillOrder::getStatus, OrderStatus.CANCELLED.getCode())
                            .set(SeckillOrder::getStatus, OrderStatus.REFUNDED.getCode()));
            return "订单已超时取消，已为你退款";
        }
        throw new BusinessException("订单状态异常，请稍后重试");
    }

    @Override
    @Transactional
    public SeckillOrderVO verifyOrderByCode(String verifyCode, Long userId) {
        throw new BusinessException("秒杀券属于优惠券，请在团购订单中使用");
    }

    private List<SeckillOrderVO> buildOrderVOList(List<SeckillOrder> orders) {
        if (orders.isEmpty()) return List.of();

        Set<Long> couponIds = orders.stream().map(SeckillOrder::getCouponId).collect(Collectors.toSet());
        Map<Long, Coupon> couponMap = couponMapper.selectBatchIds(couponIds).stream()
                .collect(Collectors.toMap(Coupon::getId, c -> c));
        Set<Long> merchantIds = couponMap.values().stream().map(Coupon::getMerchantId).collect(Collectors.toSet());
        Map<Long, String> merchantNameMap = merchantIds.isEmpty() ? Map.of() : merchantMapper.selectBatchIds(merchantIds).stream()
                .collect(Collectors.toMap(Merchant::getId, Merchant::getName));

        return orders.stream()
                .map(o -> buildOrderVO(o, couponMap.get(o.getCouponId()), null, merchantNameMap))
                .collect(Collectors.toList());
    }

    private SeckillOrderVO buildOrderVO(SeckillOrder order, Coupon coupon, Merchant merchant) {
        return buildOrderVO(order, coupon, merchant, Map.of());
    }

    private SeckillOrderVO buildOrderVO(SeckillOrder order, Coupon coupon, Merchant merchant, Map<Long, String> merchantNameMap) {
        String merchantName = "";
        if (merchant != null) {
            merchantName = merchant.getName();
        } else if (coupon != null) {
            merchantName = merchantNameMap.getOrDefault(coupon.getMerchantId(), "");
        }
        return SeckillOrderVO.builder()
                .id(order.getId())
                .couponId(order.getCouponId())
                .couponTitle(coupon != null ? coupon.getTitle() : "")
                .merchantId(coupon != null ? coupon.getMerchantId() : null)
                .merchantName(merchantName)
                .seckillPrice(order.getSeckillPrice())
                .status(order.getStatus())
                .statusText(OrderStatus.textOf(order.getStatus()))
                // 测试环境保持与正式服务一致：订单号就是当前核销码。
                .verifyCode(String.valueOf(order.getId()))
                .createdAt(order.getCreatedAt())
                .build();
    }
}
