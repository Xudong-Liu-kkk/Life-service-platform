package com.example.enums;

import java.util.Arrays;

public enum OrderStatus {
    PENDING(0, "待支付"),
    PAID(1, "已支付"),
    CANCELLED(2, "已取消"),
    REFUNDED(3, "已退款"),
    USED(4, "已使用");

    private final int code;
    private final String text;

    OrderStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public boolean is(Integer status) {
        return status != null && status == code;
    }

    public static String textOf(Integer status) {
        return Arrays.stream(values())
                .filter(item -> item.is(status))
                .map(OrderStatus::getText)
                .findFirst()
                .orElse("未知状态");
    }
}
