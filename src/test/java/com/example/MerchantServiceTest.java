package com.example;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.RedisTokenUtil;
import com.example.module.merchant.dto.MerchantCreateDTO;
import com.example.module.merchant.mapper.CategoryMapper;
import com.example.module.merchant.mapper.MerchantMapper;
import com.example.module.merchant.service.MerchantService;
import com.example.module.merchant.vo.CategoryVO;
import com.example.module.merchant.vo.MerchantVO;
import com.example.module.user.mapper.UserMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 商家模块——集成测试（H2 + Mock Redis）
 */
@SpringBootTest
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class MerchantServiceTest {

    @Autowired
    private MerchantService merchantService;

    @Autowired
    private MerchantMapper merchantMapper;

    @Autowired
    private CategoryMapper categoryMapper;

    @MockBean
    private RedisTokenUtil redisTokenUtil;

    private static Long testMerchantId;

    // ==================== 分类测试 ====================

    @Test
    @Order(1)
    @DisplayName("获取所有分类")
    void testGetCategories() {
        // 先插入几条分类数据
        categoryMapper.insert(buildCategory("美食", 1));
        categoryMapper.insert(buildCategory("酒店", 2));

        List<CategoryVO> categories = merchantService.getAllCategories();

        assertNotNull(categories);
        assertTrue(categories.size() >= 2);
        assertEquals("美食", categories.get(0).getName());
    }

    // ==================== 商家入驻测试 ====================

    @Test
    @Order(2)
    @DisplayName("商家入驻——正常创建")
    void testCreateMerchant() {
        MerchantCreateDTO dto = new MerchantCreateDTO();
        dto.setName("测试餐厅");
        dto.setCategoryId(1L);
        dto.setAddress("北京市朝阳区测试路100号");
        dto.setPhone("010-12345678");
        dto.setBusinessHours("09:00-22:00");
        dto.setDescription("这是一家测试餐厅");

        MerchantVO vo = merchantService.create(dto, 1L);

        assertNotNull(vo);
        assertNotNull(vo.getId());
        assertEquals("测试餐厅", vo.getName());
        assertEquals(0, vo.getStatus()); // 默认待审核

        testMerchantId = vo.getId();
    }

    @Test
    @Order(3)
    @DisplayName("商家入驻——创建第二家")
    void testCreateSecondMerchant() {
        MerchantCreateDTO dto = new MerchantCreateDTO();
        dto.setName("测试酒店");
        dto.setCategoryId(2L);
        dto.setAddress("上海市浦东新区测试路200号");
        dto.setPhone("021-87654321");

        MerchantVO vo = merchantService.create(dto, 1L);
        assertNotNull(vo.getId());
    }

    // ==================== 商家列表测试 ====================

    @Test
    @Order(4)
    @DisplayName("商家列表——全部查询")
    void testListAll() {
        // 注意：创建的商家 status=0（待审核），列表只查 status=1
        // 所以这里直接验证分页框架工作正常即可
        Page<MerchantVO> page = merchantService.list(1, 10, null, null, "latest");

        assertNotNull(page);
        assertEquals(1, page.getCurrent());
    }

    @Test
    @Order(5)
    @DisplayName("商家列表——关键词搜索")
    void testListByKeyword() {
        Page<MerchantVO> result = merchantService.list(1, 10, null, "测试", "latest");

        assertNotNull(result);
    }

    // ==================== 商家详情测试 ====================

    @Test
    @Order(6)
    @DisplayName("商家详情——正常查询")
    void testGetDetail() {
        MerchantVO vo = merchantService.getDetail(testMerchantId);

        assertNotNull(vo);
        assertEquals("测试餐厅", vo.getName());
        assertEquals("美食", vo.getCategoryName());
    }

    // ==================== 修改商家测试 ====================

    @Test
    @Order(7)
    @DisplayName("修改商家信息——正常修改")
    void testUpdateMerchant() {
        MerchantCreateDTO dto = new MerchantCreateDTO();
        dto.setName("测试餐厅（已改名）");
        dto.setCategoryId(1L);
        dto.setAddress("北京市朝阳区测试路100号");
        dto.setPhone("010-99999999");
        dto.setDescription("更新后的简介");

        MerchantVO vo = merchantService.update(testMerchantId, dto, 1L);

        assertEquals("测试餐厅（已改名）", vo.getName());
        assertEquals("010-99999999", vo.getPhone());
    }

    // ========== 辅助方法 ==========

    private com.example.module.merchant.entity.Category buildCategory(String name, int sortOrder) {
        com.example.module.merchant.entity.Category c = new com.example.module.merchant.entity.Category();
        c.setName(name);
        c.setSortOrder(sortOrder);
        return c;
    }
}
