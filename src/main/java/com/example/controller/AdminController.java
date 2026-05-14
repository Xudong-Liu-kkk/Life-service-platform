package com.example.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.BusinessException;
import com.example.common.Result;
import com.example.config.AuthInterceptor;
import com.example.entity.Category;
import com.example.entity.Merchant;
import com.example.mapper.CategoryMapper;
import com.example.mapper.MerchantMapper;
import com.example.vo.MerchantVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * 管理后台控制器——需要管理员权限（role=2）
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    @Autowired private MerchantMapper merchantMapper;
    @Autowired private CategoryMapper categoryMapper;

    /** 拦截检查管理员身份 */
    private void checkAdmin(HttpServletRequest request) {
        Integer role = (Integer) request.getAttribute(AuthInterceptor.USER_ROLE_ATTR);
        if (role == null || role != 2) {
            throw new BusinessException(403, "需要管理员权限");
        }
    }

    /** 待审核商家列表 */
    @GetMapping("/merchants")
    public Result<Page<MerchantVO>> listPending(@RequestParam(defaultValue = "0") Integer status,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "20") int size,
                                                HttpServletRequest request) {
        checkAdmin(request);

        Page<Merchant> merchantPage = merchantMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<Merchant>()
                        .eq(Merchant::getStatus, status)
                        .orderByAsc(Merchant::getCreatedAt));

        Page<MerchantVO> voPage = new Page<>(page, size, merchantPage.getTotal());
        voPage.setRecords(merchantPage.getRecords().stream()
                .map(this::buildVO).collect(Collectors.toList()));
        return Result.ok(voPage);
    }

    /** 审核商家（通过/拒绝） */
    @PutMapping("/merchants/{id}")
    public Result<?> review(@PathVariable Long id, @RequestBody Map<String, Integer> body,
                            HttpServletRequest request) {
        checkAdmin(request);

        Merchant merchant = merchantMapper.selectById(id);
        if (merchant == null) throw new BusinessException("商家不存在");

        Integer status = body.get("status");
        if (status == null || (status != 1 && status != 2)) {
            throw new BusinessException("状态值无效（1=通过, 2=拒绝）");
        }

        merchant.setStatus(status);
        merchantMapper.updateById(merchant);
        return Result.ok(status == 1 ? "已通过" : "已拒绝");
    }

    private MerchantVO buildVO(Merchant m) {
        String catName = "";
        if (m.getCategoryId() != null) {
            Category cat = categoryMapper.selectById(m.getCategoryId());
            if (cat != null) catName = cat.getName();
        }
        return MerchantVO.builder()
                .id(m.getId()).name(m.getName()).categoryId(m.getCategoryId())
                .categoryName(catName).address(m.getAddress()).phone(m.getPhone())
                .openingTime(m.getOpeningTime()).closingTime(m.getClosingTime())
                .description(m.getDescription()).coverImage(m.getCoverImage())
                .status(m.getStatus()).createdAt(m.getCreatedAt())
                .build();
    }
}
