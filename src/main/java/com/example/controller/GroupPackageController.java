package com.example.controller;

import com.example.common.Result;
import com.example.common.UserContext;
import com.example.dto.GroupPackageCreateDTO;
import com.example.dto.GroupPackageOrderCreateDTO;
import com.example.dto.GroupPackageOrderPayDTO;
import com.example.service.GroupPackageService;
import com.example.vo.CouponVO;
import com.example.vo.GroupPackageOrderVO;
import com.example.vo.GroupPackageVO;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/group-package")
public class GroupPackageController {

    @Autowired
    private GroupPackageService groupPackageService;

    /** 商家创建团购套餐。 */
    @PostMapping
    public Result<GroupPackageVO> create(@Valid @RequestBody GroupPackageCreateDTO dto) {
        return Result.ok("创建成功", groupPackageService.create(dto, UserContext.getUserId()));
    }

    /** 商家下的团购套餐列表。 */
    @GetMapping
    public Result<List<GroupPackageVO>> list(@RequestParam Long merchantId) {
        return Result.ok(groupPackageService.listByMerchant(merchantId));
    }

    /** 团购套餐详情。 */
    @GetMapping("/{id}")
    public Result<GroupPackageVO> getPackage(@PathVariable Long id) {
        return Result.ok(groupPackageService.getPackage(id));
    }

    /** 商家经营页的套餐管理列表。 */
    @GetMapping("/manage")
    public Result<List<GroupPackageVO>> listManage(@RequestParam Long merchantId) {
        return Result.ok(groupPackageService.listManage(merchantId, UserContext.getUserId()));
    }

    /** 商家下架套餐。 */
    @PostMapping("/{id}/offline")
    public Result<?> offline(@PathVariable Long id) {
        groupPackageService.offline(id, UserContext.getUserId());
        return Result.ok("已下架");
    }

    /** 用户创建团购订单。 */
    @PostMapping("/{id}/orders")
    public Result<GroupPackageOrderVO> createOrder(@PathVariable Long id,
                                                   @RequestBody(required = false) GroupPackageOrderCreateDTO dto) {
        return Result.ok("下单成功", groupPackageService.createOrder(id, UserContext.getUserId(), dto));
    }

    /** 查询套餐可用优惠券。 */
    @GetMapping("/{id}/coupons")
    public Result<List<CouponVO>> listPackageUsableCoupons(@PathVariable Long id) {
        return Result.ok(groupPackageService.listUsableCouponsByPackage(id, UserContext.getUserId()));
    }

    /** 我的团购订单。 */
    @GetMapping("/orders")
    public Result<List<GroupPackageOrderVO>> listOrders() {
        return Result.ok(groupPackageService.listOrders(UserContext.getUserId()));
    }

    /** 商家查看本店订单。 */
    @GetMapping("/merchant-orders")
    public Result<List<GroupPackageOrderVO>> listMerchantOrders(@RequestParam Long merchantId) {
        return Result.ok(groupPackageService.listMerchantOrders(merchantId, UserContext.getUserId()));
    }

    /** 团购订单详情。 */
    @GetMapping("/orders/{orderId}")
    public Result<GroupPackageOrderVO> getOrder(@PathVariable Long orderId) {
        return Result.ok(groupPackageService.getOrder(orderId, UserContext.getUserId()));
    }

    /** 查询订单可用优惠券。 */
    @GetMapping("/orders/{orderId}/coupons")
    public Result<List<CouponVO>> listUsableCoupons(@PathVariable Long orderId) {
        return Result.ok(groupPackageService.listUsableCoupons(orderId, UserContext.getUserId()));
    }

    /** 支付团购订单。 */
    @PostMapping("/orders/{orderId}/pay")
    public Result<GroupPackageOrderVO> pay(@PathVariable Long orderId,
                                           @RequestBody(required = false) GroupPackageOrderPayDTO dto) {
        return Result.ok("支付成功", groupPackageService.payOrder(orderId, UserContext.getUserId(), dto));
    }

    /** 取消团购订单。 */
    @PostMapping("/orders/{orderId}/cancel")
    public Result<GroupPackageOrderVO> cancel(@PathVariable Long orderId) {
        return Result.ok("操作成功", groupPackageService.cancelOrder(orderId, UserContext.getUserId()));
    }

    /** 商家核销订单。 */
    @PostMapping("/orders/{orderId}/verify")
    public Result<GroupPackageOrderVO> verify(@PathVariable Long orderId) {
        return Result.ok("核销成功", groupPackageService.verifyOrder(orderId, UserContext.getUserId()));
    }

    /** 通过核销码核销订单。 */
    @PostMapping("/orders/verify")
    public Result<GroupPackageOrderVO> verifyByCode(@RequestParam String code) {
        return Result.ok("核销成功", groupPackageService.verifyOrderByCode(code, UserContext.getUserId()));
    }
}
