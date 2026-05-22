package com.example.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 商家经营中心视图，聚合订单、套餐和评价的核心经营数据。
 */
@Data
@Builder
public class MerchantDashboardVO {
    private Long merchantId;
    private String merchantName;
    private Integer todayOrderCount;
    private Integer pendingVerifyCount;
    private BigDecimal todayIncome;
    private Integer packageCount;
    private Integer activePackageCount;
    private Integer totalSoldCount;
    private Double avgRating;
    private Integer reviewCount;
    private List<TopPackageVO> topPackages;
    private List<GroupPackageOrderVO> recentOrders;
    private List<ReviewVO> latestReviews;

    @Data
    @Builder
    public static class TopPackageVO {
        private Long id;
        private String title;
        private BigDecimal salePrice;
        private Integer soldCount;
        private Integer stock;
        private Integer status;
    }

    @Data
    @Builder
    public static class ReviewVO {
        private Long id;
        private Long userId;
        private String userName;
        private Integer rating;
        private String content;
        private LocalDateTime createdAt;
    }
}
