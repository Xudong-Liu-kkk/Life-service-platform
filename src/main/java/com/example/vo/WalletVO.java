package com.example.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
public class WalletVO {
    private Long id;
    private Long userId;
    private BigDecimal balance;
    private LocalDateTime updatedAt;
}
