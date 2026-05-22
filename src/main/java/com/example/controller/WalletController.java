package com.example.controller;

import com.example.common.Result;
import com.example.common.UserContext;
import com.example.dto.WalletRechargeDTO;
import com.example.service.WalletService;
import com.example.vo.WalletTransactionVO;
import com.example.vo.WalletVO;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/wallet")
public class WalletController {

    @Autowired
    private WalletService walletService;

    /** 查看当前用户钱包。 */
    @GetMapping
    public Result<WalletVO> getWallet() {
        return Result.ok(walletService.getWallet(UserContext.getUserId()));
    }

    /** 余额充值。 */
    @PostMapping("/recharge")
    public Result<WalletVO> recharge(@Valid @RequestBody WalletRechargeDTO dto) {
        return Result.ok("充值成功", walletService.recharge(UserContext.getUserId(), dto));
    }

    /** 钱包流水。 */
    @GetMapping("/transactions")
    public Result<List<WalletTransactionVO>> listTransactions() {
        return Result.ok(walletService.listTransactions(UserContext.getUserId()));
    }
}
