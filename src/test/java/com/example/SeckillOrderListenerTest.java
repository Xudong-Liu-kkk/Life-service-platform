package com.example;

import com.example.common.SeckillRedisService;
import com.example.common.SoldOutCache;
import com.example.dto.SeckillOrderMessage;
import com.example.dto.SeckillOrderTimeoutMessage;
import com.example.entity.SeckillCoupon;
import com.example.entity.SeckillOrder;
import com.example.listener.SeckillOrderListener;
import com.example.mapper.SeckillCouponMapper;
import com.example.mapper.SeckillOrderMapper;
import com.rabbitmq.client.Channel;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SeckillOrderListenerTest {

    @BeforeAll
    static void initMybatisPlusTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), SeckillOrder.class);
    }

    @Test
    @DisplayName("秒杀订单落库时同步扣减 MySQL 剩余库存")
    void handleSeckillOrderDecrementsMysqlRemainingStock() throws IOException {
        SeckillOrderMapper orderMapper = mock(SeckillOrderMapper.class);
        SeckillCouponMapper couponMapper = mock(SeckillCouponMapper.class);
        SeckillOrderListener listener = listener(orderMapper, couponMapper);
        Channel channel = mock(Channel.class);
        SeckillCoupon seckill = seckillCoupon(2001L, 1001L, 5, 4);
        when(orderMapper.selectById(9001L)).thenReturn(null);
        when(couponMapper.selectById(2001L)).thenReturn(seckill);
        when(couponMapper.decrementRemainingQty(2001L)).thenReturn(1);

        listener.handleSeckillOrder(orderMessage(9001L, 2001L, 3001L), channel, 10L);

        verify(couponMapper).decrementRemainingQty(2001L);
        verify(orderMapper).insert(any(SeckillOrder.class));
        verify(channel).basicAck(10L, false);
    }

    @Test
    @DisplayName("MySQL 剩余库存扣减失败时不创建订单并重新入队")
    void handleSeckillOrderRequeuesWhenMysqlRemainingStockNotEnough() throws IOException {
        SeckillOrderMapper orderMapper = mock(SeckillOrderMapper.class);
        SeckillCouponMapper couponMapper = mock(SeckillCouponMapper.class);
        SeckillOrderListener listener = listener(orderMapper, couponMapper);
        Channel channel = mock(Channel.class);
        when(orderMapper.selectById(9002L)).thenReturn(null);
        when(couponMapper.selectById(2002L)).thenReturn(seckillCoupon(2002L, 1002L, 5, 0));
        when(couponMapper.decrementRemainingQty(2002L)).thenReturn(0);

        listener.handleSeckillOrder(orderMessage(9002L, 2002L, 3002L), channel, 11L);

        verify(orderMapper, never()).insert(any(SeckillOrder.class));
        verify(channel).basicNack(11L, false, true);
    }

    @Test
    @DisplayName("待支付订单超时取消时回补 MySQL 剩余库存")
    void handleOrderTimeoutIncrementsMysqlRemainingStock() throws IOException {
        SeckillOrderMapper orderMapper = mock(SeckillOrderMapper.class);
        SeckillCouponMapper couponMapper = mock(SeckillCouponMapper.class);
        SeckillOrderListener listener = listener(orderMapper, couponMapper);
        Channel channel = mock(Channel.class);
        SeckillOrder order = new SeckillOrder();
        order.setId(9003L);
        order.setCouponId(1003L);
        order.setSeckillCouponId(2003L);
        order.setUserId(3003L);
        when(orderMapper.selectById(9003L)).thenReturn(order);
        when(orderMapper.update(eq(null), any())).thenReturn(1);
        when(couponMapper.selectById(2003L)).thenReturn(seckillCoupon(2003L, 1003L, 5, 3));

        listener.handleOrderTimeout(new SeckillOrderTimeoutMessage(9003L), channel, 12L);

        verify(couponMapper).incrementRemainingQty(2003L);
        verify(channel).basicAck(12L, false);
    }

    private SeckillOrderListener listener(SeckillOrderMapper orderMapper, SeckillCouponMapper couponMapper) {
        SeckillOrderListener listener = new SeckillOrderListener();
        ReflectionTestUtils.setField(listener, "seckillOrderMapper", orderMapper);
        ReflectionTestUtils.setField(listener, "seckillCouponMapper", couponMapper);
        ReflectionTestUtils.setField(listener, "rabbitTemplate", mock(RabbitTemplate.class));
        ReflectionTestUtils.setField(listener, "seckillRedisService", mock(SeckillRedisService.class));
        ReflectionTestUtils.setField(listener, "soldOutCache", mock(SoldOutCache.class));
        return listener;
    }

    private SeckillOrderMessage orderMessage(Long orderId, Long seckillCouponId, Long userId) {
        SeckillOrderMessage msg = new SeckillOrderMessage();
        msg.setOrderId(orderId);
        msg.setSeckillCouponId(seckillCouponId);
        msg.setUserId(userId);
        return msg;
    }

    private SeckillCoupon seckillCoupon(Long id, Long couponId, int totalQty, int remainingQty) {
        SeckillCoupon seckill = new SeckillCoupon();
        seckill.setId(id);
        seckill.setCouponId(couponId);
        seckill.setSeckillPrice(new BigDecimal("9.90"));
        seckill.setTotalQty(totalQty);
        seckill.setRemainingQty(remainingQty);
        seckill.setStartTime(LocalDateTime.now().minusHours(1));
        seckill.setEndTime(LocalDateTime.now().plusHours(1));
        seckill.setStatus(1);
        return seckill;
    }
}
