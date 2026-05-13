package com.example.module.search.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 搜索关键词实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("search_keyword")
public class SearchKeyword extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关键词 */
    private String keyword;

    /** 搜索次数 */
    private Integer searchCount;
}
