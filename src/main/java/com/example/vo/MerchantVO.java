package com.example.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
@Builder
public class MerchantVO {

    private Long id;
    private String name;
    private Long categoryId;
    private String categoryName;
    private String address;
    private String phone;
    private LocalTime openingTime;
    private LocalTime closingTime;
    private String description;
    private String coverImage;
    private String images;
    private java.math.BigDecimal latitude;
    private java.math.BigDecimal longitude;
    private Double avgRating;
    private Integer reviewCount;
    private Integer status;
    private LocalDateTime createdAt;

    /** 营业时间文本 */
    public String getBusinessHours() {
        if (openingTime != null && closingTime != null) {
            return openingTime.toString() + "-" + closingTime.toString();
        }
        return null;
    }
}
