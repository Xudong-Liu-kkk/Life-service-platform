package com.example.search;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.common.BusinessException;
import com.example.entity.Category;
import com.example.entity.Merchant;
import com.example.mapper.CategoryMapper;
import com.example.mapper.MerchantMapper;
import com.example.mapper.ReviewMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

/**
 * 负责把数据库商户同步到搜索索引。
 *
 * <p>这里不承担业务主流程，只做索引维护：商户创建、修改、审核、删除后由监听器或调用方触发同步。
 * ES 不可用时吞掉异常，避免影响主数据写入。</p>
 */
@lombok.extern.slf4j.Slf4j
@Service
public class MerchantSearchIndexService {
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private final MerchantMapper merchantMapper;
    private final CategoryMapper categoryMapper;
    private final ReviewMapper reviewMapper;
    private final ObjectProvider<MerchantSearchRepository> repositoryProvider;

    public MerchantSearchIndexService(MerchantMapper merchantMapper,
                                      CategoryMapper categoryMapper,
                                      ReviewMapper reviewMapper,
                                      ObjectProvider<MerchantSearchRepository> repositoryProvider) {
        this.merchantMapper = merchantMapper;
        this.categoryMapper = categoryMapper;
        this.reviewMapper = reviewMapper;
        this.repositoryProvider = repositoryProvider;
    }

    public void syncMerchant(Merchant merchant) {
        MerchantSearchRepository repository = repositoryProvider.getIfAvailable();
        if (repository == null || merchant == null || merchant.getId() == null) {
            return;
        }
        try {
            // 失效商户直接删索引；有效商户则重建文档。
            if (!Integer.valueOf(1).equals(merchant.getStatus())) {
                repository.delete(merchant.getId());
                return;
            }
            repository.save(toDocument(merchant));
        } catch (RuntimeException ignored) {
            // 搜索索引是辅助能力，失败时不阻塞商户创建、审核或修改。
        }
    }

    public void delete(Long merchantId) {
        MerchantSearchRepository repository = repositoryProvider.getIfAvailable();
        if (repository == null || merchantId == null) {
            return;
        }
        try {
            // 删除操作只需要清理索引，不回表。
            repository.delete(merchantId);
        } catch (RuntimeException ignored) {
            // 删除索引失败不影响主流程，后续重建可修复。
        }
    }

    public int rebuildAll() {
        MerchantSearchRepository repository = repositoryProvider.getIfAvailable();
        if (repository == null) {
            throw new BusinessException("ES 商户搜索仓储未启用，请检查 Elasticsearch 配置");
        }
        try {
            // 重建索引时先删后建，确保映射和旧数据一起刷新。
            repository.recreateIndex();
            List<Merchant> merchants = merchantMapper.selectList(new LambdaQueryWrapper<Merchant>()
                    .eq(Merchant::getStatus, 1));
            int count = 0;
            for (Merchant merchant : merchants) {
                repository.save(toDocument(merchant));
                count++;
            }
            return count;
        } catch (RuntimeException e) {
            log.error("重建商户搜索索引失败", e);
            throw new BusinessException("ES 商户搜索索引重建失败：" + rootMessage(e));
        }
    }

    private MerchantSearchDocument toDocument(Merchant merchant) {
        // 索引文档只保留搜索页需要的字段，避免把整张商户表都塞进 ES。
        Category category = merchant.getCategoryId() == null ? null : categoryMapper.selectById(merchant.getCategoryId());
        return MerchantSearchDocument.builder()
                .id(merchant.getId())
                .name(merchant.getName())
                .categoryId(merchant.getCategoryId())
                .categoryName(category == null ? null : category.getName())
                .address(merchant.getAddress())
                .coverImage(merchant.getCoverImage())
                .status(merchant.getStatus())
                .latitude(merchant.getLatitude())
                .longitude(merchant.getLongitude())
                .createdAt(merchant.getCreatedAt() == null ? null : merchant.getCreatedAt().toString())
                .businessHours(formatBusinessHours(merchant))
                .avgRating(computeAvgRating(merchant.getId()))
                .reviewCount(computeReviewCount(merchant.getId()))
                .build();
    }

    private String formatBusinessHours(Merchant merchant) {
        if (merchant.getOpeningTime() == null || merchant.getClosingTime() == null) {
            return null;
        }
        return merchant.getOpeningTime().format(TIME_FORMATTER) + "-" + merchant.getClosingTime().format(TIME_FORMATTER);
    }

    private Double computeAvgRating(Long merchantId) {
        List<com.example.entity.Review> reviews = reviewMapper.selectList(
                new LambdaQueryWrapper<com.example.entity.Review>().eq(com.example.entity.Review::getMerchantId, merchantId));
        double avg = reviews.stream()
                .map(com.example.entity.Review::getRating)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .average()
                .orElse(0);
        return Math.round(avg * 10.0) / 10.0;
    }

    private Integer computeReviewCount(Long merchantId) {
        return Math.toIntExact(reviewMapper.selectCount(
                new LambdaQueryWrapper<com.example.entity.Review>().eq(com.example.entity.Review::getMerchantId, merchantId)));
    }

    private String rootMessage(Throwable throwable) {
        Throwable root = throwable;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        return root.getMessage() == null ? throwable.getMessage() : root.getMessage();
    }
}
