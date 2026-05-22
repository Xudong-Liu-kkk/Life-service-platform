package com.example;

import com.example.dto.WalletRechargeDTO;
import com.example.entity.Wallet;
import com.example.entity.WalletTransaction;
import com.example.mapper.WalletMapper;
import com.example.mapper.WalletTransactionMapper;
import com.example.service.WalletService;
import com.example.vo.WalletTransactionVO;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class WalletTransactionServiceTest {

    @Autowired private WalletService walletService;
    @Autowired private WalletMapper walletMapper;
    @Autowired private WalletTransactionMapper walletTransactionMapper;

    @MockBean private com.example.common.RedisTokenUtil redisTokenUtil;

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () ->
                "jdbc:h2:mem:testdb_wallet_transaction;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER");
    }

    @Test
    @DisplayName("钱包流水只返回当前用户记录并按创建时间倒序")
    void listTransactionsReturnsCurrentUserRecordsNewestFirst() {
        Long userId = 7001L;
        recharge(userId, "50.00");
        Wallet wallet = walletMapper.selectById(walletService.getWallet(userId).getId());
        WalletTransaction payment = new WalletTransaction();
        payment.setWalletId(wallet.getId());
        payment.setUserId(userId);
        payment.setType(2);
        payment.setAmount(new BigDecimal("12.00"));
        payment.setBalanceAfter(new BigDecimal("38.00"));
        payment.setOrderId(99001L);
        payment.setRemark("测试支付");
        walletTransactionMapper.insert(payment);

        recharge(8001L, "99.00");

        List<WalletTransactionVO> transactions = walletService.listTransactions(userId);

        assertEquals(2, transactions.size());
        assertEquals(2, transactions.get(0).getType());
        assertEquals(0, new BigDecimal("12.00").compareTo(transactions.get(0).getAmount()));
        assertEquals(1, transactions.get(1).getType());
        assertEquals(0, new BigDecimal("50.00").compareTo(transactions.get(1).getAmount()));
    }

    private void recharge(Long userId, String amount) {
        WalletRechargeDTO dto = new WalletRechargeDTO();
        dto.setAmount(new BigDecimal(amount));
        walletService.recharge(userId, dto);
    }
}
