package com.example.service;

import com.example.dto.WalletRechargeDTO;
import com.example.vo.WalletTransactionVO;
import com.example.vo.WalletVO;

import java.util.List;

public interface WalletService {

    WalletVO getWallet(Long userId);

    WalletVO recharge(Long userId, WalletRechargeDTO dto);

    List<WalletTransactionVO> listTransactions(Long userId);
}
