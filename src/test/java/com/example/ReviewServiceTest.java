package com.example;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.BusinessException;
import com.example.common.RedisTokenUtil;
import com.example.module.review.dto.ReviewCreateDTO;
import com.example.module.review.service.ReviewService;
import com.example.module.review.vo.ReviewVO;
import com.example.module.user.dto.RegisterDTO;
import com.example.module.user.service.UserService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 评价模块——集成测试（H2 + Mock Redis）
 */
@SpringBootTest
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ReviewServiceTest {

    @Autowired
    private ReviewService reviewService;

    @Autowired
    private UserService userService;

    @MockBean
    private RedisTokenUtil redisTokenUtil;

    private static Long testUserId;
    private static final Long TEST_MERCHANT_ID = 1L;

    // ==================== 准备数据 ====================

    @Test
    @Order(1)
    @DisplayName("准备工作——注册测试用户")
    void setUpUser() {
        RegisterDTO dto = new RegisterDTO();
        dto.setPhone("13900001111");
        dto.setUsername("reviewer");
        dto.setPassword("123456");
        var vo = userService.register(dto);
        testUserId = vo.getId();
        assertNotNull(testUserId);
    }

    // ==================== 发表评价测试 ====================

    @Test
    @Order(2)
    @DisplayName("发表评价——5星好评")
    void testCreateReview() {
        ReviewCreateDTO dto = new ReviewCreateDTO();
        dto.setMerchantId(TEST_MERCHANT_ID);
        dto.setRating(5);
        dto.setContent("非常好吃！推荐！");

        ReviewVO vo = reviewService.create(dto, testUserId);

        assertNotNull(vo.getId());
        assertEquals(5, vo.getRating());
        assertEquals("非常好吃！推荐！", vo.getContent());
        assertEquals(TEST_MERCHANT_ID, vo.getMerchantId());
    }

    @Test
    @Order(3)
    @DisplayName("发表评价——3星普通评价")
    void testCreateLowRatingReview() {
        ReviewCreateDTO dto = new ReviewCreateDTO();
        dto.setMerchantId(TEST_MERCHANT_ID);
        dto.setRating(3);
        dto.setContent("一般般吧");

        ReviewVO vo = reviewService.create(dto, testUserId);
        assertNotNull(vo.getId());
        assertEquals(3, vo.getRating());
    }

    // ==================== 评价列表测试 ====================

    @Test
    @Order(4)
    @DisplayName("评价列表——按商家查询")
    void testListByMerchant() {
        Page<ReviewVO> page = reviewService.listByMerchant(TEST_MERCHANT_ID, 1, 10);

        assertNotNull(page);
        assertEquals(2, page.getTotal());
        assertEquals(2, page.getRecords().size());
        // 最新评价在前
        assertEquals(3, page.getRecords().get(0).getRating());
        assertEquals(5, page.getRecords().get(1).getRating());
    }

    @Test
    @Order(5)
    @DisplayName("评价列表——空列表")
    void testListEmptyMerchant() {
        Page<ReviewVO> page = reviewService.listByMerchant(999L, 1, 10);

        assertNotNull(page);
        assertEquals(0, page.getTotal());
    }

    // ==================== 删除评价测试 ====================

    @Test
    @Order(6)
    @DisplayName("删除评价——本人删除成功")
    void testDeleteOwnReview() {
        // 先发一条评价
        ReviewCreateDTO dto = new ReviewCreateDTO();
        dto.setMerchantId(TEST_MERCHANT_ID);
        dto.setRating(4);
        dto.setContent("待删除");
        ReviewVO vo = reviewService.create(dto, testUserId);

        // 删除
        reviewService.delete(vo.getId(), testUserId, 0);

        // 确认已删除
        Page<ReviewVO> page = reviewService.listByMerchant(TEST_MERCHANT_ID, 1, 10);
        assertEquals(2, page.getTotal()); // 回到 2 条
    }

    @Test
    @Order(7)
    @DisplayName("删除评价——非本人无权删除")
    void testDeleteNotOwn() {
        ReviewCreateDTO dto = new ReviewCreateDTO();
        dto.setMerchantId(TEST_MERCHANT_ID);
        dto.setRating(2);
        dto.setContent("你别删");
        ReviewVO vo = reviewService.create(dto, testUserId);

        assertThrows(BusinessException.class, () ->
                reviewService.delete(vo.getId(), 999L, 0));
    }
}
