package com.example.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.common.BusinessException;
import com.example.dto.WalletRechargeDTO;
import com.example.entity.Wallet;
import com.example.entity.WalletTransaction;
import com.example.mapper.WalletMapper;
import com.example.mapper.WalletTransactionMapper;
import com.example.service.WalletService;
import com.example.service.domain.WalletDomainService;
import com.example.vo.WalletTransactionVO;
import com.example.vo.WalletVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class WalletServiceImpl implements WalletService {

    @Autowired
    private WalletMapper walletMapper;

    @Autowired
    private WalletTransactionMapper walletTransactionMapper;

    @Autowired
    private WalletDomainService walletDomainService;

    @Override
    @Transactional
    public WalletVO getWallet(Long userId) {
        return buildVO(walletDomainService.getOrCreateWallet(userId));
    }

    @Override
    @Transactional
    public WalletVO recharge(Long userId, WalletRechargeDTO dto) {
        if (dto.getAmount() == null || dto.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("充值金额必须大于0");
        }
        Wallet wallet = walletDomainService.getOrCreateWallet(userId);
        BigDecimal newBalance = wallet.getBalance().add(dto.getAmount());
        walletMapper.update(null,
                new LambdaUpdateWrapper<Wallet>()
                        .eq(Wallet::getId, wallet.getId())
                        .set(Wallet::getBalance, newBalance));
        wallet.setBalance(newBalance);

        WalletTransaction transaction = new WalletTransaction();
        transaction.setWalletId(wallet.getId());
        transaction.setUserId(userId);
        transaction.setType(1);
        transaction.setAmount(dto.getAmount());
        transaction.setBalanceAfter(newBalance);
        transaction.setRemark("钱包充值");
        walletTransactionMapper.insert(transaction);
        return buildVO(wallet);
    }

    @Override
    public List<WalletTransactionVO> listTransactions(Long userId) {
        return walletTransactionMapper.selectList(new LambdaQueryWrapper<WalletTransaction>()
                        .eq(WalletTransaction::getUserId, userId)
                        .orderByDesc(WalletTransaction::getCreatedAt)
                        .orderByDesc(WalletTransaction::getId))
                .stream()
                .map(this::buildTransactionVO)
                .collect(Collectors.toList());
    }

    WalletVO buildVO(Wallet wallet) {
        return WalletVO.builder()
                .id(wallet.getId())
                .userId(wallet.getUserId())
                .balance(wallet.getBalance())
                .updatedAt(wallet.getUpdatedAt())
                .build();
    }

    private WalletTransactionVO buildTransactionVO(WalletTransaction transaction) {
        return WalletTransactionVO.builder()
                .id(transaction.getId())
                .type(transaction.getType())
                .amount(transaction.getAmount())
                .balanceAfter(transaction.getBalanceAfter())
                .orderId(transaction.getOrderId())
                .remark(transaction.getRemark())
                .createdAt(transaction.getCreatedAt())
                .build();
    }
}
