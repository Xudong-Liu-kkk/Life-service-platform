package com.example.controller;
import com.example.common.UserContext;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.Result;
import com.example.dto.MerchantCreateDTO;
import com.example.service.MerchantService;
import com.example.vo.CategoryVO;
import com.example.vo.MerchantDashboardVO;
import com.example.vo.MerchantVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商家控制器
 */
@RestController
@RequestMapping("/api/merchant")
public class MerchantController {

    @Autowired
    private MerchantService merchantService;

    /**
     * 获取所有分类。
     */
    @GetMapping("/categories")
    public Result<List<CategoryVO>> getCategories() {
        return Result.ok(merchantService.getAllCategories());
    }

    /**
     * 商家入驻，位置是必填字段，后续附近搜索和 GEO 索引都依赖它。
     */
    @PostMapping
    public Result<MerchantVO> create(@Valid @RequestBody MerchantCreateDTO dto,
                                     HttpServletRequest request) {
        Long userId = UserContext.getUserId();
        MerchantVO vo = merchantService.create(dto, userId);
        return Result.ok("入驻申请已提交，请等待审核", vo);
    }

    /**
     * 商家列表（分页 + 分类/附近/评分/最新），关键词搜索统一走搜索页。
     */
    @GetMapping
    public Result<Page<MerchantVO>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "latest") String sortBy,
            @RequestParam(required = false) BigDecimal lat,
            @RequestParam(required = false) BigDecimal lng,
            @RequestParam(defaultValue = "5") BigDecimal radiusKm) {
        Page<MerchantVO> result = merchantService.list(page, size, categoryId, keyword, sortBy, lat, lng, radiusKm);
        return Result.ok(result);
    }

    /**
     * 我的商家列表，返回当前用户名下的商户。
     */
    @GetMapping("/my")
    public Result<List<MerchantVO>> listMine() {
        Long userId = UserContext.getUserId();
        return Result.ok(merchantService.listMine(userId));
    }

    /**
     * 商家经营中心，展示订单、评价、套餐等经营数据。
     */
    @GetMapping("/{id}/dashboard")
    public Result<MerchantDashboardVO> dashboard(@PathVariable Long id) {
        return Result.ok(merchantService.getDashboard(id, UserContext.getUserId()));
    }

    /**
     * 商家详情，优先走详情缓存。
     */
    @GetMapping("/{id}")
    public Result<MerchantVO> getDetail(@PathVariable Long id) {
        return Result.ok(merchantService.getDetail(id));
    }

    /**
     * 修改商家信息，修改后会同步失效缓存并刷新搜索索引。
     */
    @PutMapping("/{id}")
    public Result<MerchantVO> update(@PathVariable Long id,
                                     @Valid @RequestBody MerchantCreateDTO dto,
                                     HttpServletRequest request) {
        Long userId = UserContext.getUserId();
        MerchantVO vo = merchantService.update(id, dto, userId);
        return Result.ok("修改成功", vo);
    }
}
