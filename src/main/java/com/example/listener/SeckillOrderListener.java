package com.example.listener;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.common.SeckillRedisService;
import com.example.common.SoldOutCache;
import com.example.dto.SeckillOrderMessage;
import com.example.dto.SeckillOrderTimeoutMessage;
import com.example.entity.SeckillCoupon;
import com.example.entity.SeckillOrder;
import com.example.mapper.SeckillCouponMapper;
import com.example.mapper.SeckillOrderMapper;
import com.rabbitmq.client.Channel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.LocalDateTime;

import static com.example.config.RabbitMQConfig.SECKILL_EXCHANGE;
import static com.example.config.RabbitMQConfig.SECKILL_ORDER_DELAY_ROUTING_KEY;
import static com.example.config.RabbitMQConfig.SECKILL_ORDER_QUEUE;
import static com.example.config.RabbitMQConfig.SECKILL_ORDER_TIMEOUT_QUEUE;

/**
 * 秒杀订单 MQ 消费者 —— 异步落库
 */
@Slf4j
@Profile("!test")
@Component
public class SeckillOrderListener {

    @Autowired
    private SeckillOrderMapper seckillOrderMapper;

    @Autowired
    private SeckillCouponMapper seckillCouponMapper;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private SeckillRedisService seckillRedisService;

    @Autowired
    private SoldOutCache soldOutCache;

    @RabbitListener(queues = SECKILL_ORDER_QUEUE, ackMode = "MANUAL")
    @Transactional
    public void handleSeckillOrder(SeckillOrderMessage msg, Channel channel,
                                   @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        try {
            // 幂等校验：orderId 已存在表示这条 MQ 消息已经创建过订单。
            if (seckillOrderMapper.selectById(msg.getOrderId()) != null) {
                channel.basicAck(deliveryTag, false);
                return;
            }

            SeckillCoupon seckill = seckillCouponMapper.selectById(msg.getSeckillCouponId());
            if (seckill == null) {
                log.warn("秒杀订单落库失败，秒杀券不存在: orderId={}, seckillCouponId={}",
                        msg.getOrderId(), msg.getSeckillCouponId());
                channel.basicAck(deliveryTag, false);
                return;
            }

            // 创建秒杀订单
            SeckillOrder order = new SeckillOrder();
            order.setId(msg.getOrderId());
            order.setCouponId(seckill.getCouponId());
            order.setSeckillCouponId(msg.getSeckillCouponId());
            order.setUserId(msg.getUserId());
            order.setSeckillPrice(seckill.getSeckillPrice());
            order.setStatus(0); // 待支付
            seckillOrderMapper.insert(order);

            rabbitTemplate.convertAndSend(SECKILL_EXCHANGE, SECKILL_ORDER_DELAY_ROUTING_KEY,
                    new SeckillOrderTimeoutMessage(order.getId()));

            channel.basicAck(deliveryTag, false);
        } catch (DuplicateKeyException e) {
            log.info("秒杀订单已存在，忽略重复消息: {}", msg);
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("秒杀订单落库异常: {}", msg, e);
            // 拒绝并重新入队
            channel.basicNack(deliveryTag, false, true);
        }
    }

    @RabbitListener(queues = SECKILL_ORDER_TIMEOUT_QUEUE, ackMode = "MANUAL")
    @Transactional
    public void handleOrderTimeout(SeckillOrderTimeoutMessage msg, Channel channel,
                                   @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        try {
            SeckillOrder order = seckillOrderMapper.selectById(msg.getOrderId());
            if (order == null) {
                channel.basicAck(deliveryTag, false);
                return;
            }

            int updated = seckillOrderMapper.update(null,
                    new LambdaUpdateWrapper<SeckillOrder>()
                            .eq(SeckillOrder::getId, msg.getOrderId())
                            .eq(SeckillOrder::getStatus, 0)
                            .set(SeckillOrder::getStatus, 2));

            if (updated == 1) {
                SeckillCoupon seckill = seckillCouponMapper.selectById(order.getSeckillCouponId());
                if (seckill != null && LocalDateTime.now().isBefore(seckill.getEndTime())) {
                    seckillRedisService.releaseStock(order.getCouponId());
                    seckillRedisService.releaseUser(order.getCouponId(), order.getUserId());
                    soldOutCache.clear(order.getCouponId());
                }
            }

            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("处理秒杀订单超时异常: {}", msg, e);
            channel.basicNack(deliveryTag, false, true);
        }
    }
}
