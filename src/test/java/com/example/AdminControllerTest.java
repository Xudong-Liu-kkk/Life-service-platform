package com.example;

import com.example.common.UserContext;
import com.example.controller.AdminController;
import com.example.entity.Category;
import com.example.entity.Merchant;
import com.example.mapper.CategoryMapper;
import com.example.mapper.MerchantMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AdminControllerTest {

    @Autowired private AdminController adminController;
    @Autowired private CategoryMapper categoryMapper;
    @Autowired private MerchantMapper merchantMapper;

    @MockBean private com.example.common.RedisTokenUtil redisTokenUtil;

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () ->
                "jdbc:h2:mem:testdb_admin_controller;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER");
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    @DisplayName("管理员审核通过商家时响应message包含提示文案")
    void reviewApprovedMerchantReturnsMessageText() {
        UserContext.set(1L, 2);
        Long merchantId = createPendingMerchant();

        var result = adminController.review(merchantId, Map.of("status", 1), null);

        assertEquals(200, result.getCode());
        assertEquals("已通过", result.getMessage());
        assertNull(result.getData());
        assertEquals(1, merchantMapper.selectById(merchantId).getStatus());
    }

    private Long createPendingMerchant() {
        Category category = new Category();
        category.setName("后台测试" + UUID.randomUUID());
        category.setSortOrder(1);
        categoryMapper.insert(category);

        Merchant merchant = new Merchant();
        merchant.setName("后台审核测试店");
        merchant.setCategoryId(category.getId());
        merchant.setAddress("测试地址");
        merchant.setPhone("010-66668888");
        merchant.setCoverImage("test.jpg");
        merchant.setUserId(2L);
        merchant.setStatus(0);
        merchantMapper.insert(merchant);
        return merchant.getId();
    }
}
