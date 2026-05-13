package com.example.vo;

import lombok.Builder;
import lombok.Data;

/**
 * 热搜关键词视图
 */
@Data
@Builder
public class SearchKeywordVO {

    private String keyword;
    private Integer searchCount;
}
