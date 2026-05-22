package com.example.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.example.common.Result;
import com.example.common.UserContext;
import com.example.config.SentinelConfig;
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

    /** 秒杀抢购，结果由服务层返回成功/失败原因。 */
    @PostMapping("/{couponId}/grab")
    @SentinelResource(value = SentinelConfig.SECKILL_GRAB_RESOURCE, blockHandler = "handleGrabBlocked")
    public Result<SeckillResultVO> grab(@PathVariable Long couponId) {
        Long userId = UserContext.getUserId();
        SeckillResultVO result = seckillService.grab(couponId, userId);
        if (result.getCode() == 0) {
            return Result.ok(result.getMessage(), result);
        }
        return Result.fail(result.getMessage());
    }

    /** Sentinel 在入口处拒绝请求时走这里，避免限流异常继续冒泡成 500。 */
    public static Result<SeckillResultVO> handleGrabBlocked(Long couponId, BlockException ex) {
        SeckillResultVO result = SeckillResultVO.builder()
                .code(5)
                .message("当前抢购人数过多，请稍后再试")
                .couponId(couponId)
                .build();
        return Result.fail(429, result.getMessage());
    }

    /** 我的秒杀订单。 */
    @GetMapping("/orders")
    public Result<List<SeckillOrderVO>> listOrders() {
        Long userId = UserContext.getUserId();
        return Result.ok(seckillService.listOrders(userId));
    }

    /** 秒杀券不进入商家到店核销订单，接口保留用于兼容旧前端。 */
    @GetMapping("/merchant-orders")
    public Result<List<SeckillOrderVO>> listMerchantOrders(@RequestParam Long merchantId) {
        Long userId = UserContext.getUserId();
        return Result.ok(seckillService.listMerchantOrders(merchantId, userId));
    }

    /** 模拟支付秒杀订单。 */
    @PostMapping("/orders/{orderId}/pay")
    public Result<?> payOrder(@PathVariable Long orderId) {
        Long userId = UserContext.getUserId();
        return Result.ok(seckillService.payOrder(orderId, userId));
    }

    /** 秒杀券不能到店核销，消费核销统一走团购订单。 */
    @PostMapping("/orders/verify")
    public Result<SeckillOrderVO> verifyByCode(@RequestParam String code) {
        return Result.ok("核销成功", seckillService.verifyOrderByCode(code, UserContext.getUserId()));
    }
}
