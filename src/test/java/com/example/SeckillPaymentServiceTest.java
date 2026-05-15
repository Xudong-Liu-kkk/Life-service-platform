package com.example;

import com.example.entity.SeckillOrder;
import com.example.mapper.SeckillOrderMapper;
import com.example.mapper.UserCouponMapper;
import com.example.service.SeckillService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SeckillPaymentServiceTest {

    @Autowired private SeckillService seckillService;
    @Autowired private SeckillOrderMapper seckillOrderMapper;
    @Autowired private UserCouponMapper userCouponMapper;

    @MockBean private com.example.common.RedisTokenUtil redisTokenUtil;

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () ->
                "jdbc:h2:mem:testdb_seckill_payment;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER");
    }

    @Test
    @DisplayName("支付待支付订单后发券，重复支付不重复发券")
    void payPendingOrderIssuesCouponOnce() {
        SeckillOrder order = buildOrder(91001L, 1001L, 2001L, 3001L, 0);
        seckillOrderMapper.insert(order);

        assertEquals("支付成功", seckillService.payOrder(order.getId(), order.getUserId()));
        assertEquals(1, seckillOrderMapper.selectById(order.getId()).getStatus());
        assertEquals(1, userCouponMapper.findByUserId(order.getUserId()).size());

        assertEquals("订单已支付", seckillService.payOrder(order.getId(), order.getUserId()));
        assertEquals(1, userCouponMapper.findByUserId(order.getUserId()).size());
    }

    @Test
    @DisplayName("支付已取消订单会转为已退款")
    void payCancelledOrderRefunds() {
        SeckillOrder order = buildOrder(91002L, 1002L, 2002L, 3002L, 2);
        seckillOrderMapper.insert(order);

        assertEquals("订单已超时取消，已为你退款", seckillService.payOrder(order.getId(), order.getUserId()));
        assertEquals(3, seckillOrderMapper.selectById(order.getId()).getStatus());
        assertEquals(0, userCouponMapper.findByUserId(order.getUserId()).size());
    }

    private SeckillOrder buildOrder(Long orderId, Long couponId, Long seckillCouponId, Long userId, Integer status) {
        SeckillOrder order = new SeckillOrder();
        order.setId(orderId);
        order.setCouponId(couponId);
        order.setSeckillCouponId(seckillCouponId);
        order.setUserId(userId);
        order.setSeckillPrice(new BigDecimal("9.90"));
        order.setStatus(status);
        return order;
    }
}
