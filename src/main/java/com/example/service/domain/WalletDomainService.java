package com.example.service.domain;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.common.BusinessException;
import com.example.entity.Wallet;
import com.example.entity.WalletTransaction;
import com.example.mapper.WalletMapper;
import com.example.mapper.WalletTransactionMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * 钱包领域服务，统一封装余额变更和流水写入。
 */
@Service
public class WalletDomainService {

    private static final int TRANSACTION_TYPE_PAYMENT = 2;
    private static final int TRANSACTION_TYPE_REFUND = 3;

    @Autowired private WalletMapper walletMapper;
    @Autowired private WalletTransactionMapper walletTransactionMapper;

    public Wallet getOrCreateWallet(Long userId) {
        Wallet wallet = walletMapper.selectOne(new LambdaQueryWrapper<Wallet>()
                .eq(Wallet::getUserId, userId));
        if (wallet != null) {
            return wallet;
        }
        Wallet created = new Wallet();
        created.setUserId(userId);
        created.setBalance(BigDecimal.ZERO);
        walletMapper.insert(created);
        return created;
    }

    public Wallet debit(Long userId, Long orderId, BigDecimal amount, String remark) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("支付金额不能小于0");
        }
        Wallet wallet = getOrCreateWallet(userId);
        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new BusinessException("钱包余额不足");
        }

        BigDecimal balanceAfter = wallet.getBalance().subtract(amount);
        updateBalance(wallet, balanceAfter, "钱包余额变动，请重试");
        insertTransaction(wallet, userId, orderId, TRANSACTION_TYPE_PAYMENT, amount, balanceAfter, remark);
        wallet.setBalance(balanceAfter);
        return wallet;
    }

    public Wallet refund(Long userId, Long orderId, BigDecimal amount, String remark) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("退款金额不能小于0");
        }
        Wallet wallet = getOrCreateWallet(userId);
        BigDecimal balanceAfter = wallet.getBalance().add(amount);
        updateBalance(wallet, balanceAfter, "钱包余额变动，请重试");
        insertTransaction(wallet, userId, orderId, TRANSACTION_TYPE_REFUND, amount, balanceAfter, remark);
        wallet.setBalance(balanceAfter);
        return wallet;
    }

    private void updateBalance(Wallet wallet, BigDecimal balanceAfter, String message) {
        int updated = walletMapper.update(null, new LambdaUpdateWrapper<Wallet>()
                .eq(Wallet::getId, wallet.getId())
                .eq(Wallet::getBalance, wallet.getBalance())
                .set(Wallet::getBalance, balanceAfter));
        if (updated != 1) {
            throw new BusinessException(message);
        }
    }

    private void insertTransaction(Wallet wallet, Long userId, Long orderId, Integer type,
                                   BigDecimal amount, BigDecimal balanceAfter, String remark) {
        WalletTransaction transaction = new WalletTransaction();
        transaction.setWalletId(wallet.getId());
        transaction.setUserId(userId);
        transaction.setType(type);
        transaction.setAmount(amount);
        transaction.setBalanceAfter(balanceAfter);
        transaction.setOrderId(orderId);
        transaction.setRemark(remark);
        walletTransactionMapper.insert(transaction);
    }
}
