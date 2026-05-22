package com.example;

import com.example.vo.MerchantVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MerchantVOCacheSerializationTest {

    @Test
    @DisplayName("商户 VO 缓存反序列化会忽略 businessHours 计算属性")
    void merchantVOIgnoresComputedBusinessHoursWhenReadingCache() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
        MerchantVO merchant = MerchantVO.builder()
                .id(1L)
                .name("缓存营业时间店")
                .openingTime(LocalTime.of(9, 0))
                .closingTime(LocalTime.of(21, 30))
                .build();
        String json = objectMapper.writeValueAsString(merchant);

        MerchantVO restored = objectMapper.readValue(json, MerchantVO.class);

        assertEquals("缓存营业时间店", restored.getName());
        assertEquals("09:00-21:30", restored.getBusinessHours());
    }
}
