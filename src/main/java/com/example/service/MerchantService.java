package com.example.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.dto.MerchantCreateDTO;
import com.example.vo.CategoryVO;
import com.example.vo.MerchantDashboardVO;
import com.example.vo.MerchantVO;

import java.math.BigDecimal;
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
     * 商家列表（分页 + 分类筛选 + 排序）。
     *
     * <p>keyword 参数保留给旧前端兼容，但列表接口不再使用它做搜索；
     * 关键词搜索统一走 /api/search/all，由 ES 负责商户名称匹配。</p>
     *
     * @param sortBy 排序方式：latest（最新）/ nearby（附近）/ rating、popular（评分高评价多）
     */
    Page<MerchantVO> list(int page, int size, Long categoryId, String keyword, String sortBy);

    Page<MerchantVO> list(int page, int size, Long categoryId, String keyword, String sortBy,
                          BigDecimal lat, BigDecimal lng, BigDecimal radiusKm);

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
     * 商家经营中心数据，只有商家拥有者可以查看。
     */
    MerchantDashboardVO getDashboard(Long merchantId, Long userId);

    /**
     * 获取所有分类
     */
    List<CategoryVO> getAllCategories();
}
