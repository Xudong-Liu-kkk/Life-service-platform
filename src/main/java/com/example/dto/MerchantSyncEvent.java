package com.example.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 商户变更事件，用于同步搜索索引和详情缓存。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MerchantSyncEvent {
    private Long merchantId;
    private String action;
}
