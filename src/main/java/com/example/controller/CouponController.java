package com.example.controller;

import com.example.common.Result;
import com.example.config.AuthInterceptor;
import com.example.dto.CouponCreateDTO;
import com.example.service.CouponService;
import com.example.vo.CouponVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/coupon")
public class CouponController {

    @Autowired
    private CouponService couponService;

    /** 商家创建优惠券 */
    @PostMapping
    public Result<CouponVO> create(@Valid @RequestBody CouponCreateDTO dto,
                                   HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        return Result.ok("创建成功", couponService.create(dto, userId));
    }

    /** 商家优惠券列表（公开，传userId判断领取状态） */
    @GetMapping
    public Result<List<CouponVO>> listByMerchant(@RequestParam Long merchantId,
                                                  HttpServletRequest request) {
        Long currentUserId = tryGetUserId(request);
        return Result.ok(couponService.listByMerchant(merchantId, currentUserId));
    }

    private Long tryGetUserId(HttpServletRequest request) {
        try { return (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR); }
        catch (Exception e) { return null; }
    }

    /** 用户领取优惠券 */
    @PostMapping("/{id}/claim")
    public Result<?> claim(@PathVariable Long id, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        couponService.claim(id, userId);
        return Result.ok("领取成功");
    }

    /** 我的优惠券 */
    @GetMapping("/my")
    public Result<List<CouponVO>> listMyCoupons(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        return Result.ok(couponService.listMyCoupons(userId));
    }

    @Autowired private org.springframework.jdbc.core.JdbcTemplate jt;

    @GetMapping("/debug")
    public Result<?> debug() {
        List<Map<String, Object>> rows = jt.queryForList("SELECT * FROM user_coupon");
        return Result.ok(rows);
    }

    /** 删除优惠券 */
    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable Long id, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        couponService.delete(id, userId);
        return Result.ok("删除成功");
    }
}
