package com.example.controller;

import com.example.common.UserContext;
import com.example.common.Result;
import com.example.common.SeckillRedisService;
import com.example.dto.CouponCreateDTO;
import com.example.service.CouponService;
import com.example.vo.CouponVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 优惠券控制器 —— 支持普通券和秒杀券
 */
@RestController
@RequestMapping("/api/coupon")
public class CouponController {

    @Autowired
    private CouponService couponService;

    @Autowired(required = false)
    private SeckillRedisService seckillRedisService;

    /** 商家创建优惠券（普通券/秒杀券）。 */
    @PostMapping
    public Result<CouponVO> create(@Valid @RequestBody CouponCreateDTO dto,
                                   HttpServletRequest request) {
        Long userId = UserContext.getUserId();
        return Result.ok("创建成功", couponService.create(dto, userId));
    }

    /** 商家优惠券列表：公开查看，登录态只用于判断是否已领取。 */
    @GetMapping
    public Result<List<CouponVO>> listByMerchant(@RequestParam Long merchantId,
                                                  HttpServletRequest request) {
        Long currentUserId = tryGetUserId(request);
        return Result.ok(couponService.listByMerchant(merchantId, currentUserId));
    }

    /** 从 ThreadLocal 尝试获取用户 ID，未登录返回 null。 */
    private Long tryGetUserId(HttpServletRequest request) {
        try { return UserContext.getUserId(); }
        catch (Exception e) { return null; }
    }

    /** 用户领取/抢购优惠券。 */
    @PostMapping("/{id}/claim")
    public Result<?> claim(@PathVariable Long id, HttpServletRequest request) {
        Long userId = UserContext.getUserId();
        couponService.claim(id, userId);
        return Result.ok("领取成功");
    }

    /** 我的优惠券，前端会据此区分待使用和已使用。 */
    @GetMapping("/my")
    public Result<List<CouponVO>> listMyCoupons(HttpServletRequest request) {
        Long userId = UserContext.getUserId();
        return Result.ok(couponService.listMyCoupons(userId));
    }

    /** 删除优惠券。 */
    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable Long id, HttpServletRequest request) {
        Long userId = UserContext.getUserId();
        couponService.delete(id, userId);
        return Result.ok("删除成功");
    }

    /** 查看 Redis 中的秒杀券数据（调试用）。 */
    @GetMapping("/redis/{couponId}")
    public Result<?> redisInfo(@PathVariable Long couponId) {
        if (seckillRedisService == null) {
            Map<String, Object> m = new HashMap<>();
            m.put("msg", "Redis 未启用");
            return Result.ok(m);
        }
        int stock = seckillRedisService.getStock(couponId);
        Map<Object, Object> info = seckillRedisService.getInfo(couponId);
        Map<String, Object> data = new HashMap<>();
        data.put("stock", stock);
        data.put("info", info);
        return Result.ok(data);
    }

    /** 测试 Lua 抢购脚本（调试用）。 */
    @PostMapping("/redis/{couponId}/test-seckill")
    public Result<?> testSeckill(@PathVariable Long couponId, @RequestParam Long userId) {
        if (seckillRedisService == null) {
            return Result.fail("Redis 未启用");
        }
        long result = seckillRedisService.executeSeckill(couponId, userId);
        Map<String, Object> data = new HashMap<>();
        data.put("result", result);
        data.put("meaning", result == 0 ? "抢购成功" : result == 1 ? "库存不足" : "重复抢购");
        data.put("remainingStock", seckillRedisService.getStock(couponId));
        return Result.ok(data);
    }
}
