package com.example.module.merchant.vo;

import lombok.Builder;
import lombok.Data;

/**
 * 分类视图对象
 */
@Data
@Builder
public class CategoryVO {

    private Long id;
    private String name;
    private String icon;
}
