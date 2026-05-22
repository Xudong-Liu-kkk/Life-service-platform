package com.example.listener;

import com.example.dto.GroupPackageOrderTimeoutMessage;
import com.example.service.GroupPackageService;
import com.rabbitmq.client.Channel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;

import static com.example.config.RabbitMQConfig.GROUP_PACKAGE_ORDER_TIMEOUT_QUEUE;

/**
 * 团购订单超时消费者。
 *
 * <p>延时消息到期后触发订单取消和库存回滚，避免用户一直占着未支付订单。</p>
 */
@Slf4j
@Profile("!test")
@Component
public class GroupPackageOrderTimeoutListener {

    @Autowired
    private GroupPackageService groupPackageService;

    @RabbitListener(queues = GROUP_PACKAGE_ORDER_TIMEOUT_QUEUE, ackMode = "MANUAL")
    public void handleOrderTimeout(GroupPackageOrderTimeoutMessage msg, Channel channel,
                                   @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        try {
            // 只要超时消息被成功消费，就按订单号执行取消逻辑。
            groupPackageService.cancelExpiredOrder(msg.getOrderId());
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("处理团购订单超时异常: {}", msg, e);
            channel.basicNack(deliveryTag, false, true);
        }
    }
}
