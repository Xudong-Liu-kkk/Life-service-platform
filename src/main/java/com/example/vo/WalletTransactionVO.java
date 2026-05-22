package com.example.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
public class WalletTransactionVO {
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private Integer type;
    private BigDecimal amount;
    private BigDecimal balanceAfter;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderId;
    private String remark;
    private LocalDateTime createdAt;
}
