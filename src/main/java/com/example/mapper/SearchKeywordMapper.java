package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.SearchKeyword;
import org.apache.ibatis.annotations.Mapper;

/**
 * 搜索关键词 Mapper
 */
@Mapper
public interface SearchKeywordMapper extends BaseMapper<SearchKeyword> {
}
