package com.example;

import com.alibaba.otter.canal.protocol.CanalEntry.Column;
import com.alibaba.otter.canal.protocol.CanalEntry.Entry;
import com.alibaba.otter.canal.protocol.CanalEntry.EntryType;
import com.alibaba.otter.canal.protocol.CanalEntry.EventType;
import com.alibaba.otter.canal.protocol.CanalEntry.Header;
import com.alibaba.otter.canal.protocol.CanalEntry.RowChange;
import com.alibaba.otter.canal.protocol.CanalEntry.RowData;
import com.example.dto.MerchantSyncEvent;
import com.example.entity.Merchant;
import com.example.mapper.MerchantMapper;
import com.example.service.domain.MerchantSyncEventPublisher;
import com.example.canal.MerchantBinlogRelay;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CanalMerchantBinlogRelayTest {
    private MerchantSyncEventPublisher merchantSyncEventPublisher;
    private MerchantMapper merchantMapper;
    private MerchantBinlogRelay relay;

    @BeforeEach
    void setUp() {
        merchantSyncEventPublisher = mock(MerchantSyncEventPublisher.class);
        merchantMapper = mock(MerchantMapper.class);
        relay = new MerchantBinlogRelay(merchantMapper, merchantSyncEventPublisher);
    }

    @Test
    @DisplayName("商户表新增会发布商户同步事件")
    void merchantInsertPublishesUpsertEvent() {
        relay.process(entry("merchant", EventType.INSERT,
                List.of(),
                List.of(column("id", "101"), column("name", "海风海鲜"))));

        verify(merchantSyncEventPublisher).publishUpsert(101L);
    }

    @Test
    @DisplayName("商户表删除会发布删除事件")
    void merchantDeletePublishesDeleteEvent() {
        relay.process(entry("merchant", EventType.DELETE,
                List.of(column("id", "102")),
                List.of()));

        verify(merchantSyncEventPublisher).publishDelete(102L);
    }

    @Test
    @DisplayName("评价表变更会触发对应商户同步")
    void reviewChangePublishesMerchantUpsertEvent() {
        relay.process(entry("review", EventType.UPDATE,
                List.of(column("merchant_id", "201")),
                List.of(column("merchant_id", "201"))));

        verify(merchantSyncEventPublisher).publishUpsert(201L);
    }

    @Test
    @DisplayName("分类表变更会同步该分类下所有商户")
    @SuppressWarnings("unchecked")
    void categoryChangePublishesAllMerchantsInCategory() {
        Merchant first = new Merchant();
        first.setId(301L);
        first.setCategoryId(88L);
        first.setStatus(1);
        first.setLatitude(new BigDecimal("39.9"));
        first.setLongitude(new BigDecimal("116.4"));

        Merchant second = new Merchant();
        second.setId(302L);
        second.setCategoryId(88L);
        second.setStatus(1);
        second.setLatitude(new BigDecimal("39.8"));
        second.setLongitude(new BigDecimal("116.5"));

        when(merchantMapper.selectList(any())).thenReturn(List.of(first, second));

        relay.process(entry("category", EventType.UPDATE,
                List.of(column("id", "88")),
                List.of(column("id", "88"))));

        verify(merchantSyncEventPublisher, times(2)).publishUpsert(any(Long.class));
        verify(merchantSyncEventPublisher).publishUpsert(301L);
        verify(merchantSyncEventPublisher).publishUpsert(302L);
    }

    private Entry entry(String tableName, EventType eventType, List<Column> beforeColumns, List<Column> afterColumns) {
        RowData.Builder rowData = RowData.newBuilder();
        beforeColumns.forEach(rowData::addBeforeColumns);
        afterColumns.forEach(rowData::addAfterColumns);
        RowChange rowChange = RowChange.newBuilder()
                .setEventType(eventType)
                .addRowDatas(rowData)
                .build();
        return Entry.newBuilder()
                .setEntryType(EntryType.ROWDATA)
                .setHeader(Header.newBuilder()
                        .setSchemaName("life_service")
                        .setTableName(tableName)
                        .build())
                .setStoreValue(rowChange.toByteString())
                .build();
    }

    private Column column(String name, String value) {
        return Column.newBuilder()
                .setName(name)
                .setValue(value)
                .build();
    }
}
