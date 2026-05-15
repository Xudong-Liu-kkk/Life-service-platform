package com.example.controller;

import com.example.common.Result;
import com.example.common.UserContext;
import com.example.service.SeckillService;
import com.example.vo.SeckillOrderVO;
import com.example.vo.SeckillResultVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 秒杀控制器 —— 抢购 + 订单查询
 */
@Profile("!test")
@RestController
@RequestMapping("/api/seckill")
public class SeckillController {

    @Autowired
    private SeckillService seckillService;

    /** 秒杀抢购 */
    @PostMapping("/{couponId}/grab")
    public Result<SeckillResultVO> grab(@PathVariable Long couponId) {
        Long userId = UserContext.getUserId();
        SeckillResultVO result = seckillService.grab(couponId, userId);
        if (result.getCode() == 0) {
            return Result.ok(result.getMessage(), result);
        }
        return Result.fail(result.getMessage());
    }

    /** 我的秒杀订单 */
    @GetMapping("/orders")
    public Result<List<SeckillOrderVO>> listOrders() {
        Long userId = UserContext.getUserId();
        return Result.ok(seckillService.listOrders(userId));
    }

    /** 模拟支付秒杀订单 */
    @PostMapping("/orders/{orderId}/pay")
    public Result<?> payOrder(@PathVariable Long orderId) {
        Long userId = UserContext.getUserId();
        return Result.ok(seckillService.payOrder(orderId, userId));
    }
}
