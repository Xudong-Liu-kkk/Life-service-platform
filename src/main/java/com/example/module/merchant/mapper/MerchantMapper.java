package com.example.module.merchant.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.module.merchant.entity.Merchant;
import org.apache.ibatis.annotations.Mapper;

/**
 * 商家 Mapper
 */
@Mapper
public interface MerchantMapper extends BaseMapper<Merchant> {
}
