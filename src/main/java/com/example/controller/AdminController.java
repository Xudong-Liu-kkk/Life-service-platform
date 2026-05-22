package com.example.controller;
import com.example.common.UserContext;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.BusinessException;
import com.example.common.Result;
import com.example.entity.Category;
import com.example.entity.Merchant;
import com.example.mapper.CategoryMapper;
import com.example.mapper.MerchantMapper;
import com.example.search.MerchantSearchIndexService;
import com.example.service.domain.MerchantSyncEventPublisher;
import com.example.vo.MerchantVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * 管理后台控制器：只处理管理员审核、搜索索引重建等后台动作。
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    @Autowired private MerchantMapper merchantMapper;
    @Autowired private CategoryMapper categoryMapper;
    @Autowired private MerchantSearchIndexService merchantSearchIndexService;
    @Autowired(required = false) private MerchantSyncEventPublisher merchantSyncEventPublisher;

    /** 拦截检查管理员身份。 */
    private void checkAdmin(HttpServletRequest request) {
        Integer role = UserContext.getRole();
        if (role == null || role != 2) {
            throw new BusinessException(403, "需要管理员权限");
        }
    }

    /** 待审核商家列表。 */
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

    /** 审核商家（通过/拒绝），审核完成后会触发搜索索引同步。 */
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
        if (merchantSyncEventPublisher != null) {
            merchantSyncEventPublisher.publishUpsert(merchant.getId());
        }
        // 操作文案放在 message 字段，前端 toast 统一读取 message 展示。
        return Result.ok(status == 1 ? "已通过" : "已拒绝", null);
    }

    /** 重建商户搜索索引，用于 ES 首次接入或数据修复。 */
    @PostMapping("/search/merchants/rebuild")
    public Result<Integer> rebuildMerchantSearchIndex(HttpServletRequest request) {
        checkAdmin(request);
        int count = merchantSearchIndexService.rebuildAll();
        return Result.ok("商户搜索索引重建完成，共同步 " + count + " 个商户", count);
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
