package com.example.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.dto.MerchantCreateDTO;
import com.example.vo.CategoryVO;
import com.example.vo.MerchantVO;

import java.util.List;

/**
 * 商家服务接口
 */
public interface MerchantService {

    /**
     * 商家入驻
     */
    MerchantVO create(MerchantCreateDTO dto, Long userId);

    /**
     * 商家列表（分页 + 分类筛选 + 关键词搜索 + 排序）
     *
     * @param sortBy 排序方式：latest（最新）/ popular（最热，评分高评价多）
     */
    Page<MerchantVO> list(int page, int size, Long categoryId, String keyword, String sortBy);

    /**
     * 当前用户创建的商家列表，包含待审核/已通过/已拒绝状态。
     */
    List<MerchantVO> listMine(Long userId);

    /**
     * 商家详情
     */
    MerchantVO getDetail(Long id);

    /**
     * 修改商家信息
     */
    MerchantVO update(Long id, MerchantCreateDTO dto, Long userId);

    /**
     * 获取所有分类
     */
    List<CategoryVO> getAllCategories();
}
