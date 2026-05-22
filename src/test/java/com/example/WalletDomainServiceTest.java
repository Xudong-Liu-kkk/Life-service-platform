package com.example;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.common.BusinessException;
import com.example.dto.RegisterDTO;
import com.example.dto.WalletRechargeDTO;
import com.example.entity.WalletTransaction;
import com.example.mapper.WalletTransactionMapper;
import com.example.service.UserService;
import com.example.service.WalletService;
import com.example.service.domain.WalletDomainService;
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
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class WalletDomainServiceTest {

    @Autowired private UserService userService;
    @Autowired private WalletService walletService;
    @Autowired private WalletDomainService walletDomainService;
    @Autowired private WalletTransactionMapper walletTransactionMapper;

    @MockBean private com.example.common.RedisTokenUtil redisTokenUtil;

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () ->
                "jdbc:h2:mem:testdb_wallet_domain;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER");
    }

    @Test
    @DisplayName("钱包领域服务扣款成功后更新余额并写入支付流水")
    void debitWritesPaymentTransaction() {
        Long userId = registerUser("walletDebitUser", "13700000001");
        recharge(userId, "100.00");

        walletDomainService.debit(userId, 80001L, new BigDecimal("35.50"), "测试支付");

        assertEquals(0, new BigDecimal("64.50").compareTo(walletService.getWallet(userId).getBalance()));
        WalletTransaction transaction = findTransaction(userId, 80001L, 2);
        assertEquals(0, new BigDecimal("35.50").compareTo(transaction.getAmount()));
        assertEquals(0, new BigDecimal("64.50").compareTo(transaction.getBalanceAfter()));
        assertEquals("测试支付", transaction.getRemark());
    }

    @Test
    @DisplayName("钱包余额不足时扣款失败且不写支付流水")
    void debitRejectsInsufficientBalance() {
        Long userId = registerUser("walletInsufficientUser", "13700000002");
        recharge(userId, "20.00");

        assertThrows(BusinessException.class,
                () -> walletDomainService.debit(userId, 80002L, new BigDecimal("21.00"), "余额不足支付"));

        assertEquals(0, new BigDecimal("20.00").compareTo(walletService.getWallet(userId).getBalance()));
        assertEquals(0L, walletTransactionMapper.selectCount(new LambdaQueryWrapper<WalletTransaction>()
                .eq(WalletTransaction::getUserId, userId)
                .eq(WalletTransaction::getOrderId, 80002L)
                .eq(WalletTransaction::getType, 2)));
    }

    @Test
    @DisplayName("钱包领域服务退款成功后更新余额并写入退款流水")
    void refundWritesRefundTransaction() {
        Long userId = registerUser("walletRefundUser", "13700000003");
        recharge(userId, "50.00");

        walletDomainService.refund(userId, 80003L, new BigDecimal("12.30"), "测试退款");

        assertEquals(0, new BigDecimal("62.30").compareTo(walletService.getWallet(userId).getBalance()));
        WalletTransaction transaction = findTransaction(userId, 80003L, 3);
        assertEquals(0, new BigDecimal("12.30").compareTo(transaction.getAmount()));
        assertEquals(0, new BigDecimal("62.30").compareTo(transaction.getBalanceAfter()));
        assertEquals("测试退款", transaction.getRemark());
    }

    private Long registerUser(String username, String phone) {
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername(username);
        dto.setPhone(phone);
        dto.setPassword("123456");
        return userService.register(dto).getId();
    }

    private void recharge(Long userId, String amount) {
        WalletRechargeDTO dto = new WalletRechargeDTO();
        dto.setAmount(new BigDecimal(amount));
        walletService.recharge(userId, dto);
    }

    private WalletTransaction findTransaction(Long userId, Long orderId, Integer type) {
        return walletTransactionMapper.selectOne(new LambdaQueryWrapper<WalletTransaction>()
                .eq(WalletTransaction::getUserId, userId)
                .eq(WalletTransaction::getOrderId, orderId)
                .eq(WalletTransaction::getType, type));
    }
}
