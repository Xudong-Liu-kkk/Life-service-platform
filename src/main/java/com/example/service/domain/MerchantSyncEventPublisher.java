package com.example.service.domain;

import com.example.dto.MerchantSyncEvent;

public interface MerchantSyncEventPublisher {
    void publish(Long merchantId, String action);
    default void publishUpsert(Long merchantId) {
        publish(merchantId, "UPSERT");
    }
    default void publishDelete(Long merchantId) {
        publish(merchantId, "DELETE");
    }
}
