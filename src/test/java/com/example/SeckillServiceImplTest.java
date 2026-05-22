package com.example;

import com.example.common.SeckillRedisService;
import com.example.common.SoldOutCache;
import com.example.mapper.CouponMapper;
import com.example.mapper.MerchantMapper;
import com.example.mapper.SeckillCouponMapper;
import com.example.mapper.SeckillOrderMapper;
import com.example.mapper.UserCouponMapper;
import com.example.service.domain.WalletDomainService;
import com.example.service.impl.SeckillServiceImpl;
import com.example.vo.SeckillResultVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SeckillServiceImplTest {

    @Test
    @DisplayName("秒杀入口从 Redis 秒杀信息构造 MQ 消息，不回源查询 MySQL 秒杀券")
    void grabUsesRedisInfoInsteadOfMysqlSeckillQuery() {
        SeckillRedisService redisService = mock(SeckillRedisService.class);
        SoldOutCache soldOutCache = mock(SoldOutCache.class);
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        SeckillCouponMapper seckillCouponMapper = mock(SeckillCouponMapper.class);
        SeckillServiceImpl service = service(redisService, soldOutCache, rabbitTemplate, seckillCouponMapper);
        Long couponId = 101L;
        Long userId = 202L;
        when(redisService.getInfo(couponId)).thenReturn(Map.of(
                "seckillId", "303",
                "seckillPrice", "9.90",
                "startTime", "2026-05-20T00:00:00",
                "endTime", "2026-05-21T00:00:00",
                "status", "1"
        ));
        when(soldOutCache.isSoldOut(couponId)).thenReturn(false);
        when(redisService.executeSeckill(couponId, userId)).thenReturn(0L);
        when(redisService.getStock(couponId)).thenReturn(99);

        SeckillResultVO result = service.grab(couponId, userId);

        assertEquals(0, result.getCode());
        assertEquals(couponId, result.getCouponId());
        assertEquals("9.90", result.getSeckillPrice().toPlainString());
        verify(seckillCouponMapper, never()).selectOne(any());
        verify(rabbitTemplate).convertAndSend(any(String.class), any(String.class),
                org.mockito.ArgumentMatchers.<Object>argThat(msg -> {
                    var orderMsg = (com.example.dto.SeckillOrderMessage) msg;
                    return orderMsg.getSeckillCouponId().equals(303L)
                            && orderMsg.getUserId().equals(userId)
                            && orderMsg.getOrderId() != null;
                }));
    }

    @Test
    @DisplayName("Redis 秒杀信息未预热时直接返回业务失败，不回源 MySQL")
    void grabFailsFastWhenRedisInfoMissing() {
        SeckillRedisService redisService = mock(SeckillRedisService.class);
        SeckillCouponMapper seckillCouponMapper = mock(SeckillCouponMapper.class);
        SeckillServiceImpl service = service(redisService, mock(SoldOutCache.class), mock(RabbitTemplate.class), seckillCouponMapper);
        Long couponId = 102L;
        when(redisService.getInfo(couponId)).thenReturn(Map.of());

        SeckillResultVO result = service.grab(couponId, 203L);

        assertEquals(6, result.getCode());
        assertEquals("秒杀活动暂不可用，请稍后再试", result.getMessage());
        verify(seckillCouponMapper, never()).selectOne(any());
        verify(redisService, never()).executeSeckill(eq(couponId), any());
    }

    private SeckillServiceImpl service(SeckillRedisService redisService,
                                       SoldOutCache soldOutCache,
                                       RabbitTemplate rabbitTemplate,
                                       SeckillCouponMapper seckillCouponMapper) {
        SeckillServiceImpl service = new SeckillServiceImpl();
        ReflectionTestUtils.setField(service, "seckillRedisService", redisService);
        ReflectionTestUtils.setField(service, "soldOutCache", soldOutCache);
        ReflectionTestUtils.setField(service, "rabbitTemplate", rabbitTemplate);
        ReflectionTestUtils.setField(service, "seckillCouponMapper", seckillCouponMapper);
        ReflectionTestUtils.setField(service, "seckillOrderMapper", mock(SeckillOrderMapper.class));
        ReflectionTestUtils.setField(service, "couponMapper", mock(CouponMapper.class));
        ReflectionTestUtils.setField(service, "merchantMapper", mock(MerchantMapper.class));
        ReflectionTestUtils.setField(service, "userCouponMapper", mock(UserCouponMapper.class));
        ReflectionTestUtils.setField(service, "walletDomainService", mock(WalletDomainService.class));
        return service;
    }
}
