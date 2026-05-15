package com.example.controller;
import com.example.common.UserContext;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.Result;
import com.example.dto.MerchantCreateDTO;
import com.example.service.MerchantService;
import com.example.vo.CategoryVO;
import com.example.vo.MerchantVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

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
     * 获取所有分类
     */
    @GetMapping("/categories")
    public Result<List<CategoryVO>> getCategories() {
        return Result.ok(merchantService.getAllCategories());
    }

    /**
     * 商家入驻
     */
    @PostMapping
    public Result<MerchantVO> create(@Valid @RequestBody MerchantCreateDTO dto,
                                     HttpServletRequest request) {
        Long userId = UserContext.getUserId();
        MerchantVO vo = merchantService.create(dto, userId);
        return Result.ok("入驻申请已提交，请等待审核", vo);
    }

    /**
     * 商家列表（分页 + 筛选）
     */
    @GetMapping
    public Result<Page<MerchantVO>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "latest") String sortBy) {
        Page<MerchantVO> result = merchantService.list(page, size, categoryId, keyword, sortBy);
        return Result.ok(result);
    }

    /**
     * 我的商家列表
     */
    @GetMapping("/my")
    public Result<List<MerchantVO>> listMine() {
        Long userId = UserContext.getUserId();
        return Result.ok(merchantService.listMine(userId));
    }

    /**
     * 商家详情
     */
    @GetMapping("/{id}")
    public Result<MerchantVO> getDetail(@PathVariable Long id) {
        return Result.ok(merchantService.getDetail(id));
    }

    /**
     * 修改商家信息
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
