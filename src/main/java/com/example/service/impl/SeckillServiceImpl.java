package com.example.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.example.common.BusinessException;
import com.example.common.SeckillRedisService;
import com.example.common.SoldOutCache;
import com.example.dto.SeckillOrderMessage;
import com.example.entity.*;
import com.example.enums.OrderStatus;
import com.example.mapper.*;
import com.example.service.SeckillService;
import com.example.service.domain.WalletDomainService;
import com.example.vo.SeckillOrderVO;
import com.example.vo.SeckillResultVO;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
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

    @Autowired
    private WalletDomainService walletDomainService;

    @Override
    public SeckillResultVO grab(Long couponId, Long userId) {
        // 秒杀入口是最高频路径，只读取预热到 Redis 的活动快照，不再回源查询 MySQL。
        SeckillSnapshot seckill = loadSeckillSnapshot(couponId);
        if (seckill == null) {
            return SeckillResultVO.builder().code(6).message("秒杀活动暂不可用，请稍后再试").build();
        }

        // 1. 活动状态和时间窗口校验
        if (seckill.status() == null || seckill.status() != 1) {
            return SeckillResultVO.builder().code(6).message("秒杀活动暂不可用，请稍后再试").build();
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(seckill.startTime())) {
            return SeckillResultVO.builder().code(3).message("秒杀还未开始").build();
        }
        if (now.isAfter(seckill.endTime())) {
            return SeckillResultVO.builder().code(4).message("秒杀已结束").build();
        }

        // 2. Caffeine 本地售罄检查
        if (soldOutCache.isSoldOut(couponId)) {
            return SeckillResultVO.builder().code(1).message("已被抢光").build();
        }

        // 3. Lua 原子抢购
        long result = seckillRedisService.executeSeckill(couponId, userId);

        if (result == 1) {
            // 库存不足 → 标记本地售罄
            soldOutCache.markSoldOut(couponId);
            return SeckillResultVO.builder().code(1).message("已被抢光").build();
        }
        if (result == 2) {
            return SeckillResultVO.builder().code(2).message("您已抢过该券").build();
        }

        // 4. 抢购成功 → 判断是否恰好售罄
        int remaining = seckillRedisService.getStock(couponId);
        if (remaining <= 0) {
            soldOutCache.markSoldOut(couponId);
        }

        // 5. 生成订单 ID，发送 MQ 异步落库
        Long orderId = IdWorker.getId();
        SeckillOrderMessage msg = new SeckillOrderMessage();
        msg.setOrderId(orderId);
        msg.setSeckillCouponId(seckill.seckillId());
        msg.setUserId(userId);
        rabbitTemplate.convertAndSend(SECKILL_EXCHANGE, SECKILL_ORDER_ROUTING_KEY, msg);

        return SeckillResultVO.builder()
                .code(0)
                .message("抢购成功")
                .couponId(couponId)
                .orderId(orderId)
                .seckillPrice(seckill.seckillPrice())
                .build();
    }

    private SeckillSnapshot loadSeckillSnapshot(Long couponId) {
        Map<Object, Object> info = seckillRedisService.getInfo(couponId);
        if (info == null || info.isEmpty()) {
            return null;
        }
        try {
            Long seckillId = Long.valueOf(requiredInfo(info, "seckillId"));
            BigDecimal seckillPrice = new BigDecimal(requiredInfo(info, "seckillPrice"));
            LocalDateTime startTime = LocalDateTime.parse(requiredInfo(info, "startTime"));
            LocalDateTime endTime = LocalDateTime.parse(requiredInfo(info, "endTime"));
            Integer status = Integer.valueOf(requiredInfo(info, "status"));
            return new SeckillSnapshot(seckillId, seckillPrice, startTime, endTime, status);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private String requiredInfo(Map<Object, Object> info, String field) {
        Object value = info.get(field);
        if (value == null || String.valueOf(value).isBlank()) {
            throw new IllegalArgumentException("Missing seckill info field: " + field);
        }
        return String.valueOf(value);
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
        // 秒杀券属于优惠券资产，不是到店消费订单；商家核销只处理团购订单。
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
            issueCoupon(order);
            return "支付成功";
        }

        SeckillOrder latest = seckillOrderMapper.selectById(orderId);
        if (latest == null || !latest.getUserId().equals(userId)) {
            throw new BusinessException("订单不存在");
        }
        if (OrderStatus.PAID.is(latest.getStatus())) {
            return "订单已支付";
        }
        if (OrderStatus.REFUNDED.is(latest.getStatus())) {
            return "订单已退款";
        }
        if (OrderStatus.CANCELLED.is(latest.getStatus())) {
            refundCancelledOrder(latest);
            return "订单已超时取消，已为你退款";
        }
        throw new BusinessException("订单状态异常，请稍后重试");
    }

    @Override
    @Transactional
    public SeckillOrderVO verifyOrderByCode(String verifyCode, Long userId) {
        throw new BusinessException("秒杀券属于优惠券，请在团购订单中使用");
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
                        .eq(SeckillOrder::getStatus, OrderStatus.CANCELLED.getCode())
                        .set(SeckillOrder::getStatus, OrderStatus.REFUNDED.getCode()));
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
                // 当前直接用订单号做核销码，便于商家端输入核销且不增加表结构。
                .verifyCode(String.valueOf(order.getId()))
                .createdAt(order.getCreatedAt())
                .build();
    }

    private record SeckillSnapshot(
            Long seckillId,
            BigDecimal seckillPrice,
            LocalDateTime startTime,
            LocalDateTime endTime,
            Integer status
    ) {}
}
