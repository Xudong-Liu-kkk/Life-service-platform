package com.example.search;

import lombok.Builder;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 写入 Elasticsearch 的商户搜索文档，只保留搜索和结果卡片需要的字段。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MerchantSearchDocument {
    private Long id;
    private String name;
    private Long categoryId;
    private String categoryName;
    private String address;
    private String coverImage;
    private Integer status;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private String createdAt;
    private String businessHours;
    private Double avgRating;
    private Integer reviewCount;
}
