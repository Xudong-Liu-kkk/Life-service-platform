package com.example;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.RedisTokenUtil;
import com.example.dto.MerchantCreateDTO;
import com.example.mapper.CategoryMapper;
import com.example.mapper.MerchantMapper;
import com.example.service.MerchantService;
import com.example.vo.CategoryVO;
import com.example.vo.MerchantVO;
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
        dto.setOpeningTime(java.time.LocalTime.of(9, 0));
        dto.setClosingTime(java.time.LocalTime.of(22, 0));
        dto.setDescription("这是一家测试餐厅");
        dto.setCoverImage("test.jpg");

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
        dto.setCoverImage("test.jpg");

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

    @Test
    @Order(6)
    @DisplayName("我的商家——只返回当前用户创建的商家")
    void testListMineOnlyReturnsCurrentUserMerchants() {
        com.example.entity.Category cat = buildCategory("我的商家测试分类", 10);
        categoryMapper.insert(cat);

        MerchantCreateDTO mine = new MerchantCreateDTO();
        mine.setName("当前用户的店");
        mine.setCategoryId(cat.getId());
        mine.setAddress("深圳市南山区测试路100号");
        mine.setPhone("0755-12345678");
        mine.setCoverImage("mine.jpg");
        merchantService.create(mine, 1L);

        MerchantCreateDTO dto = new MerchantCreateDTO();
        dto.setName("其他用户的店");
        dto.setCategoryId(cat.getId());
        dto.setAddress("广州市天河区测试路300号");
        dto.setPhone("020-12345678");
        dto.setCoverImage("other.jpg");
        merchantService.create(dto, 2L);

        List<MerchantVO> myMerchants = merchantService.listMine(1L);

        assertFalse(myMerchants.isEmpty());
        assertTrue(myMerchants.stream().allMatch(m -> !"其他用户的店".equals(m.getName())));
        assertTrue(myMerchants.stream().anyMatch(m -> "当前用户的店".equals(m.getName())));
    }

    // ==================== 商家详情测试 ====================

    @Test
    @Order(7)
    @DisplayName("商家详情——正常查询")
    void testGetDetail() {
        MerchantVO vo = merchantService.getDetail(testMerchantId);

        assertNotNull(vo);
        assertEquals("测试餐厅", vo.getName());
        assertEquals("美食", vo.getCategoryName());
    }

    // ==================== 修改商家测试 ====================

    @Test
    @Order(8)
    @DisplayName("修改商家信息——正常修改")
    void testUpdateMerchant() {
        MerchantCreateDTO dto = new MerchantCreateDTO();
        dto.setName("测试餐厅（已改名）");
        dto.setCategoryId(1L);
        dto.setAddress("北京市朝阳区测试路100号");
        dto.setPhone("010-99999999");
        dto.setDescription("更新后的简介");
        dto.setCoverImage("updated.jpg");

        MerchantVO vo = merchantService.update(testMerchantId, dto, 1L);

        assertEquals("测试餐厅（已改名）", vo.getName());
        assertEquals("010-99999999", vo.getPhone());
    }

    // ========== 辅助方法 ==========

    private com.example.entity.Category buildCategory(String name, int sortOrder) {
        com.example.entity.Category c = new com.example.entity.Category();
        c.setName(name);
        c.setSortOrder(sortOrder);
        return c;
    }
}
