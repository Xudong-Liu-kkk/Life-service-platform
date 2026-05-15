package com.example.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.BusinessException;
import com.example.dto.MerchantCreateDTO;
import com.example.entity.Category;
import com.example.entity.Merchant;
import com.example.mapper.CategoryMapper;
import com.example.mapper.MerchantMapper;
import com.example.mapper.ReviewMapper;
import com.example.service.MerchantService;
import com.example.vo.CategoryVO;
import com.example.vo.MerchantVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 商家服务实现
 */
@Service
public class MerchantServiceImpl implements MerchantService {

    @Autowired
    private MerchantMapper merchantMapper;

    @Autowired
    private CategoryMapper categoryMapper;

    @Autowired
    private ReviewMapper reviewMapper;

    @Override
    public MerchantVO create(MerchantCreateDTO dto, Long userId) {
        Merchant merchant = new Merchant();
        merchant.setName(dto.getName());
        merchant.setCategoryId(dto.getCategoryId());
        merchant.setAddress(dto.getAddress());
        merchant.setPhone(dto.getPhone());
        merchant.setOpeningTime(dto.getOpeningTime());
        merchant.setClosingTime(dto.getClosingTime());
        merchant.setDescription(dto.getDescription());
        merchant.setCoverImage(dto.getCoverImage());
        merchant.setLatitude(dto.getLatitude());
        merchant.setLongitude(dto.getLongitude());
        merchant.setUserId(userId);
        merchant.setStatus(0);

        merchantMapper.insert(merchant);
        return buildMerchantVO(merchant);
    }

    @Override
    public Page<MerchantVO> list(int page, int size, Long categoryId, String keyword, String sortBy) {
        LambdaQueryWrapper<Merchant> wrapper = new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getStatus, 1);

        if (categoryId != null) {
            wrapper.eq(Merchant::getCategoryId, categoryId);
        }

        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w
                    .like(Merchant::getName, keyword)
                    .or()
                    .like(Merchant::getAddress, keyword));
        }

        // 排序
        if ("popular".equals(sortBy)) {
            // 暂时按创建时间倒序，后续可接入评分/浏览量排序
            wrapper.orderByDesc(Merchant::getCreatedAt);
        } else {
            // 默认最新
            wrapper.orderByDesc(Merchant::getCreatedAt);
        }

        Page<Merchant> merchantPage = merchantMapper.selectPage(
                new Page<>(page, size), wrapper);

        // 转换为 VO 列表
        Page<MerchantVO> voPage = new Page<>(page, size, merchantPage.getTotal());
        voPage.setRecords(merchantPage.getRecords().stream()
                .map(this::buildMerchantVO)
                .collect(Collectors.toList()));
        return voPage;
    }

    @Override
    public List<MerchantVO> listMine(Long userId) {
        return merchantMapper.selectList(
                        new LambdaQueryWrapper<Merchant>()
                                .eq(Merchant::getUserId, userId)
                                .orderByDesc(Merchant::getCreatedAt))
                .stream()
                .map(this::buildMerchantVO)
                .collect(Collectors.toList());
    }

    @Override
    public MerchantVO getDetail(Long id) {
        Merchant merchant = merchantMapper.selectById(id);
        if (merchant == null) {
            throw new BusinessException("商家不存在");
        }
        return buildMerchantVO(merchant);
    }

    @Override
    public MerchantVO update(Long id, MerchantCreateDTO dto, Long userId) {
        Merchant merchant = merchantMapper.selectById(id);
        if (merchant == null) {
            throw new BusinessException("商家不存在");
        }
        // 只能修改自己的商家
        if (!merchant.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权限修改该商家");
        }

        merchant.setName(dto.getName());
        merchant.setCategoryId(dto.getCategoryId());
        merchant.setAddress(dto.getAddress());
        merchant.setPhone(dto.getPhone());
        merchant.setOpeningTime(dto.getOpeningTime());
        merchant.setClosingTime(dto.getClosingTime());
        merchant.setDescription(dto.getDescription());
        if (dto.getCoverImage() != null) {
            merchant.setCoverImage(dto.getCoverImage());
        }
        merchant.setLatitude(dto.getLatitude());
        merchant.setLongitude(dto.getLongitude());

        merchantMapper.updateById(merchant);
        return buildMerchantVO(merchant);
    }

    @Override
    public List<CategoryVO> getAllCategories() {
        return categoryMapper.selectList(
                        new LambdaQueryWrapper<Category>().orderByAsc(Category::getSortOrder))
                .stream()
                .map(c -> CategoryVO.builder()
                        .id(c.getId())
                        .name(c.getName())
                        .icon(c.getIcon())
                        .build())
                .collect(Collectors.toList());
    }

    // ========== 内部方法 ==========

    private MerchantVO buildMerchantVO(Merchant merchant) {
        String categoryName = null;
        if (merchant.getCategoryId() != null) {
            Category category = categoryMapper.selectById(merchant.getCategoryId());
            if (category != null) {
                categoryName = category.getName();
            }
        }

        return MerchantVO.builder()
                .id(merchant.getId())
                .name(merchant.getName())
                .categoryId(merchant.getCategoryId())
                .categoryName(categoryName)
                .address(merchant.getAddress())
                .phone(merchant.getPhone())
                .openingTime(merchant.getOpeningTime())
                .closingTime(merchant.getClosingTime())
                .description(merchant.getDescription())
                .coverImage(merchant.getCoverImage())
                .avgRating(computeAvgRating(merchant.getId()))
                .reviewCount(computeReviewCount(merchant.getId()))
                .images(merchant.getImages())
                .latitude(merchant.getLatitude())
                .longitude(merchant.getLongitude())
                .status(merchant.getStatus())
                .createdAt(merchant.getCreatedAt())
                .build();
    }

    private Double computeAvgRating(Long merchantId) {
        var reviews = reviewMapper.selectList(
                new LambdaQueryWrapper<com.example.entity.Review>()
                        .eq(com.example.entity.Review::getMerchantId, merchantId));
        if (reviews.isEmpty()) return 0.0;
        double avg = reviews.stream().mapToInt(com.example.entity.Review::getRating).average().orElse(0);
        return Math.round(avg * 10.0) / 10.0;
    }

    private Integer computeReviewCount(Long merchantId) {
        return Math.toIntExact(reviewMapper.selectCount(
                new LambdaQueryWrapper<com.example.entity.Review>()
                        .eq(com.example.entity.Review::getMerchantId, merchantId)));
    }
}
