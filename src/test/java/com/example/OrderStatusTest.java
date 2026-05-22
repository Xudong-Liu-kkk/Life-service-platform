package com.example;

import com.example.enums.OrderStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderStatusTest {

    @Test
    @DisplayName("订单状态枚举统一维护数据库状态码和展示文案")
    void orderStatusDefinesCodeAndText() {
        assertEquals(0, OrderStatus.PENDING.getCode());
        assertEquals("待支付", OrderStatus.PENDING.getText());
        assertEquals("已使用", OrderStatus.USED.getText());

        assertTrue(OrderStatus.PENDING.is(0));
        assertTrue(OrderStatus.CANCELLED.is(2));
        assertFalse(OrderStatus.PAID.is(0));
        assertEquals("已退款", OrderStatus.textOf(3));
        assertEquals("未知状态", OrderStatus.textOf(99));
    }
}
