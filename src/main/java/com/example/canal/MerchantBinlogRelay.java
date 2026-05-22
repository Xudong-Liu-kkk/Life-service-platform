package com.example.canal;

import com.alibaba.otter.canal.protocol.CanalEntry;
import com.alibaba.otter.canal.protocol.CanalEntry.Column;
import com.alibaba.otter.canal.protocol.CanalEntry.EventType;
import com.alibaba.otter.canal.protocol.CanalEntry.RowChange;
import com.alibaba.otter.canal.protocol.CanalEntry.RowData;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.entity.Merchant;
import com.example.mapper.MerchantMapper;
import com.example.service.domain.MerchantSyncEventPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 商户 binlog 事件转发器。
 */
@Component
@Profile("!test")
@RequiredArgsConstructor
public class MerchantBinlogRelay implements CanalBinlogRelay {
    private final MerchantMapper merchantMapper;
    private final MerchantSyncEventPublisher merchantSyncEventPublisher;

    @Override
    public void process(CanalEntry.Entry entry) {
        if (entry == null || entry.getEntryType() != CanalEntry.EntryType.ROWDATA) {
            return;
        }
        try {
            RowChange rowChange = RowChange.parseFrom(entry.getStoreValue());
            String tableName = entry.getHeader() == null ? null : entry.getHeader().getTableName();
            EventType eventType = rowChange.getEventType();
            for (RowData rowData : rowChange.getRowDatasList()) {
                handleRow(tableName, eventType, rowData);
            }
        } catch (Exception ignored) {
            // binlog 解析失败时不阻塞 Canal 消费线程，后续消息仍可继续处理。
        }
    }

    private void handleRow(String tableName, EventType eventType, RowData rowData) {
        Long merchantId = extractMerchantId(tableName, rowData);
        if (merchantId == null) {
            return;
        }
        if ("category".equalsIgnoreCase(tableName)) {
            syncMerchantsByCategory(merchantId);
            return;
        }
        if (eventType == EventType.DELETE) {
            merchantSyncEventPublisher.publishDelete(merchantId);
            return;
        }
        merchantSyncEventPublisher.publishUpsert(merchantId);
    }

    private Long extractMerchantId(String tableName, RowData rowData) {
        if ("merchant".equalsIgnoreCase(tableName)) {
            return firstLong(rowData.getAfterColumnsList(), rowData.getBeforeColumnsList(), "id");
        }
        if ("review".equalsIgnoreCase(tableName)) {
            return firstLong(rowData.getAfterColumnsList(), rowData.getBeforeColumnsList(), "merchant_id");
        }
        if ("group_package".equalsIgnoreCase(tableName)) {
            return firstLong(rowData.getAfterColumnsList(), rowData.getBeforeColumnsList(), "merchant_id");
        }
        if ("category".equalsIgnoreCase(tableName)) {
            return firstLong(rowData.getAfterColumnsList(), rowData.getBeforeColumnsList(), "id");
        }
        return null;
    }

    private void syncMerchantsByCategory(Long categoryId) {
        // 分类变更时不直接把分类 id 当成商户 id，而是重发该分类下所有商户的同步事件。
        List<Merchant> merchants = merchantMapper.selectList(new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getCategoryId, categoryId));
        for (Merchant merchant : merchants) {
            merchantSyncEventPublisher.publishUpsert(merchant.getId());
        }
    }

    private Long firstLong(List<Column> first, List<Column> second, String columnName) {
        for (Column column : first) {
            if (columnName.equalsIgnoreCase(column.getName())) {
                return parseLong(column.getValue());
            }
        }
        for (Column column : second) {
            if (columnName.equalsIgnoreCase(column.getName())) {
                return parseLong(column.getValue());
            }
        }
        return null;
    }

    private Long parseLong(String value) {
        try {
            return value == null || value.isBlank() ? null : Long.parseLong(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
