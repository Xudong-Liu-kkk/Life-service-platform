package com.example.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.example.common.BusinessException;
import com.example.common.SeckillRedisService;
import com.example.common.SoldOutCache;
import com.example.dto.SeckillOrderMessage;
import com.example.entity.*;
import com.example.mapper.*;
import com.example.service.SeckillService;
import com.example.vo.SeckillOrderVO;
import com.example.vo.SeckillResultVO;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.example.config.RabbitMQConfig.SECKILL_EXCHANGE;
import static com.example.config.RabbitMQConfig.SECKILL_ORDER_ROUTING_KEY;

@Profile("!test")
@Service
public class SeckillServiceImpl implements SeckillService {

    @Autowired
    private SeckillRedisService seckillRedisService;

    @Autowired
    private SoldOutCache soldOutCache;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private SeckillOrderMapper seckillOrderMapper;

    @Autowired
    private CouponMapper couponMapper;

    @Autowired
    private SeckillCouponMapper seckillCouponMapper;

    @Autowired
    private MerchantMapper merchantMapper;

    @Autowired
    private UserCouponMapper userCouponMapper;

    @Override
    public SeckillResultVO grab(Long couponId, Long userId) {
        // 1. 查秒杀券信息
        SeckillCoupon seckill = seckillCouponMapper.selectOne(
                new LambdaQueryWrapper<SeckillCoupon>()
                        .eq(SeckillCoupon::getCouponId, couponId));
        if (seckill == null) {
            throw new BusinessException("秒杀活动不存在");
        }

        // 2. 时间窗口校验
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(seckill.getStartTime())) {
            return SeckillResultVO.builder().code(3).message("秒杀还未开始").build();
        }
        if (now.isAfter(seckill.getEndTime())) {
            return SeckillResultVO.builder().code(4).message("秒杀已结束").build();
        }

        // 3. Caffeine 本地售罄检查
        if (soldOutCache.isSoldOut(couponId)) {
            return SeckillResultVO.builder().code(1).message("已被抢光").build();
        }

        // 4. Lua 原子抢购
        long result = seckillRedisService.executeSeckill(couponId, userId);

        if (result == 1) {
            // 库存不足 → 标记本地售罄
            soldOutCache.markSoldOut(couponId);
            return SeckillResultVO.builder().code(1).message("已被抢光").build();
        }
        if (result == 2) {
            return SeckillResultVO.builder().code(2).message("您已抢过该券").build();
        }

        // 5. 抢购成功 → 判断是否恰好售罄
        int remaining = seckillRedisService.getStock(couponId);
        if (remaining <= 0) {
            soldOutCache.markSoldOut(couponId);
        }

        // 6. 生成订单 ID，发送 MQ 异步落库
        Long orderId = IdWorker.getId();
        SeckillOrderMessage msg = new SeckillOrderMessage();
        msg.setOrderId(orderId);
        msg.setSeckillCouponId(seckill.getId());
        msg.setUserId(userId);
        rabbitTemplate.convertAndSend(SECKILL_EXCHANGE, SECKILL_ORDER_ROUTING_KEY, msg);

        return SeckillResultVO.builder()
                .code(0)
                .message("抢购成功")
                .couponId(couponId)
                .orderId(orderId)
                .seckillPrice(seckill.getSeckillPrice())
                .build();
    }

    @Override
    public List<SeckillOrderVO> listOrders(Long userId) {
        List<SeckillOrder> orders = seckillOrderMapper.selectList(
                new LambdaQueryWrapper<SeckillOrder>()
                        .eq(SeckillOrder::getUserId, userId)
                        .orderByDesc(SeckillOrder::getCreatedAt));

        if (orders.isEmpty()) return List.of();

        // 批量查优惠券
        Set<Long> couponIds = orders.stream().map(SeckillOrder::getCouponId).collect(Collectors.toSet());
        Map<Long, Coupon> couponMap = couponMapper.selectBatchIds(couponIds).stream()
                .collect(Collectors.toMap(Coupon::getId, c -> c));

        // 批量查商家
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
            issueCoupon(order);
            return "支付成功";
        }

        SeckillOrder latest = seckillOrderMapper.selectById(orderId);
        if (latest == null || !latest.getUserId().equals(userId)) {
            throw new BusinessException("订单不存在");
        }
        if (latest.getStatus() == 1) {
            return "订单已支付";
        }
        if (latest.getStatus() == 3) {
            return "订单已退款";
        }
        if (latest.getStatus() == 2) {
            refundCancelledOrder(latest);
            return "订单已超时取消，已为你退款";
        }
        throw new BusinessException("订单状态异常，请稍后重试");
    }

    private void issueCoupon(SeckillOrder order) {
        UserCoupon uc = new UserCoupon();
        uc.setUserId(order.getUserId());
        uc.setCouponId(order.getCouponId());
        uc.setStatus(0);
        uc.setCode(UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        userCouponMapper.insert(uc);
    }

    private void refundCancelledOrder(SeckillOrder order) {
        seckillOrderMapper.update(null,
                new LambdaUpdateWrapper<SeckillOrder>()
                        .eq(SeckillOrder::getId, order.getId())
                        .eq(SeckillOrder::getStatus, 2)
                        .set(SeckillOrder::getStatus, 3));
    }
}
