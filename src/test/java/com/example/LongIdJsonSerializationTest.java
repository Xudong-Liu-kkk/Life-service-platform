package com.example;

import com.example.vo.GroupPackageOrderVO;
import com.example.vo.MerchantVO;
import com.example.vo.SeckillOrderVO;
import com.example.vo.SeckillResultVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class LongIdJsonSerializationTest {

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Test
    @DisplayName("订单相关雪花 ID 返回给前端时应序列化为字符串，避免 JS 精度丢失")
    void serializesSnowflakeOrderIdsAsStrings() throws Exception {
        long snowflakeId = 1989549373140692993L;

        String groupOrderJson = objectMapper.writeValueAsString(GroupPackageOrderVO.builder()
                .id(snowflakeId)
                .packageAmount(new BigDecimal("128.00"))
                .payAmount(new BigDecimal("128.00"))
                .status(0)
                .build());
        String seckillOrderJson = objectMapper.writeValueAsString(SeckillOrderVO.builder()
                .id(snowflakeId)
                .seckillPrice(new BigDecimal("9.90"))
                .status(0)
                .build());
        String seckillResultJson = objectMapper.writeValueAsString(SeckillResultVO.builder()
                .code(0)
                .message("抢购成功")
                .orderId(snowflakeId)
                .build());

        assertThat(groupOrderJson).contains("\"id\":\"1989549373140692993\"");
        assertThat(seckillOrderJson).contains("\"id\":\"1989549373140692993\"");
        assertThat(seckillResultJson).contains("\"orderId\":\"1989549373140692993\"");
    }

    @Test
    @DisplayName("商户营业时间应返回给前端列表和详情页展示")
    void serializesMerchantBusinessHours() throws Exception {
        String json = objectMapper.writeValueAsString(MerchantVO.builder()
                .id(1L)
                .name("晨光餐厅")
                .openingTime(LocalTime.of(9, 30))
                .closingTime(LocalTime.of(22, 0))
                .build());

        assertThat(json).contains("\"businessHours\":\"09:30-22:00\"");
    }
}
