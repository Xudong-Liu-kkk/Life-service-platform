package com.example.service.impl;

import com.example.dto.MerchantSyncEvent;
import com.example.service.domain.MerchantSyncEventPublisher;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Service;

import static com.example.config.RabbitMQConfig.MERCHANT_SYNC_EXCHANGE;
import static com.example.config.RabbitMQConfig.MERCHANT_SYNC_ROUTING_KEY;

/**
 * 商户同步事件发布器。
 *
 * <p>商户写库后不直接改 ES，而是先发同步事件，再交给消费者统一处理索引和缓存失效。</p>
 */
@Service
@ConditionalOnBean(RabbitTemplate.class)
public class MerchantSyncEventPublisherImpl implements MerchantSyncEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public MerchantSyncEventPublisherImpl(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @Override
    public void publish(Long merchantId, String action) {
        if (merchantId == null) {
            return;
        }
        // 发布的只是同步意图，真正的索引更新交给消费者完成。
        rabbitTemplate.convertAndSend(MERCHANT_SYNC_EXCHANGE, MERCHANT_SYNC_ROUTING_KEY,
                new MerchantSyncEvent(merchantId, action));
    }
}
