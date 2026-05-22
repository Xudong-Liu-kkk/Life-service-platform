package com.example;

import com.example.dto.MerchantSyncEvent;
import com.example.entity.Merchant;
import com.example.listener.MerchantSyncListener;
import com.example.mapper.MerchantMapper;
import com.example.search.MerchantSearchIndexService;
import com.example.service.domain.MerchantDetailCacheService;
import com.example.service.domain.MerchantListCacheService;
import com.rabbitmq.client.Channel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MerchantSyncListenerTest {

    @Test
    @DisplayName("商户更新消息会同步 ES 并失效详情缓存和列表缓存")
    void upsertEventSyncsIndexAndEvictsCaches() throws Exception {
        MerchantMapper merchantMapper = mock(MerchantMapper.class);
        MerchantSearchIndexService indexService = mock(MerchantSearchIndexService.class);
        MerchantDetailCacheService detailCacheService = mock(MerchantDetailCacheService.class);
        MerchantListCacheService listCacheService = mock(MerchantListCacheService.class);
        Channel channel = mock(Channel.class);
        Merchant merchant = new Merchant();
        merchant.setId(10L);
        merchant.setCategoryId(3L);
        when(merchantMapper.selectById(10L)).thenReturn(merchant);

        MerchantSyncListener listener = listener(merchantMapper, indexService, detailCacheService, listCacheService);

        listener.handle(new MerchantSyncEvent(10L, "UPSERT"), channel, 99L);

        verify(indexService).syncMerchant(merchant);
        verify(detailCacheService).evict(10L);
        verify(listCacheService).evictCategory(3L);
        verify(channel).basicAck(99L, false);
    }

    @Test
    @DisplayName("商户删除消息会删除 ES 文档并失效缓存")
    void deleteEventDeletesIndexAndEvictsCaches() throws Exception {
        MerchantMapper merchantMapper = mock(MerchantMapper.class);
        MerchantSearchIndexService indexService = mock(MerchantSearchIndexService.class);
        MerchantDetailCacheService detailCacheService = mock(MerchantDetailCacheService.class);
        MerchantListCacheService listCacheService = mock(MerchantListCacheService.class);
        Channel channel = mock(Channel.class);

        MerchantSyncListener listener = listener(merchantMapper, indexService, detailCacheService, listCacheService);

        listener.handle(new MerchantSyncEvent(11L, "DELETE"), channel, 100L);

        verify(indexService).delete(11L);
        verify(detailCacheService).evict(11L);
        verify(channel).basicAck(100L, false);
    }

    private MerchantSyncListener listener(MerchantMapper merchantMapper,
                                          MerchantSearchIndexService indexService,
                                          MerchantDetailCacheService detailCacheService,
                                          MerchantListCacheService listCacheService) {
        MerchantSyncListener listener = new MerchantSyncListener();
        ReflectionTestUtils.setField(listener, "merchantMapper", merchantMapper);
        ReflectionTestUtils.setField(listener, "merchantSearchIndexService", indexService);
        ReflectionTestUtils.setField(listener, "merchantDetailCacheService", detailCacheService);
        ReflectionTestUtils.setField(listener, "merchantListCacheService", listCacheService);
        return listener;
    }
}
