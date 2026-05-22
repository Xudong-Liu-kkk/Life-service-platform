package com.example.listener;

import com.example.dto.MerchantSyncEvent;
import com.example.entity.Merchant;
import com.example.mapper.MerchantMapper;
import com.example.search.MerchantSearchIndexService;
import com.example.service.domain.MerchantDetailCacheService;
import com.example.service.domain.MerchantListCacheService;
import com.rabbitmq.client.Channel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;

import static com.example.config.RabbitMQConfig.MERCHANT_SYNC_QUEUE;

/**
 * 商户变更同步消费者：把数据库变更同步到 ES，并失效商户详情/列表缓存。
 */
@Slf4j
@Profile("!test")
@Component
public class MerchantSyncListener {

    @Autowired
    private MerchantMapper merchantMapper;

    @Autowired
    private MerchantSearchIndexService merchantSearchIndexService;

    @Autowired(required = false)
    private MerchantDetailCacheService merchantDetailCacheService;

    @Autowired(required = false)
    private MerchantListCacheService merchantListCacheService;

    @RabbitListener(queues = MERCHANT_SYNC_QUEUE, ackMode = "MANUAL")
    @Transactional
    public void handle(MerchantSyncEvent event, Channel channel,
                       @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        try {
            if (event == null || event.getMerchantId() == null) {
                channel.basicAck(deliveryTag, false);
                return;
            }
            // 删除事件直接清索引；普通更新则回表重建索引文档。
            Merchant merchant = merchantMapper.selectById(event.getMerchantId());
            if ("DELETE".equalsIgnoreCase(event.getAction())) {
                merchantSearchIndexService.delete(event.getMerchantId());
            } else if (merchant != null) {
                merchantSearchIndexService.syncMerchant(merchant);
            }
            // 索引变更后，详情缓存和列表缓存都要失效，避免前端看到旧数据。
            if (merchantDetailCacheService != null) {
                merchantDetailCacheService.evict(event.getMerchantId());
            }
            if (merchantListCacheService != null && merchant != null) {
                // 商户变更只影响所属分类的列表缓存，避免一个分类变更导致所有分类列表重建。
                merchantListCacheService.evictCategory(merchant.getCategoryId());
            }
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("商户同步消息处理失败: {}", event, e);
            channel.basicNack(deliveryTag, false, true);
        }
    }
}
