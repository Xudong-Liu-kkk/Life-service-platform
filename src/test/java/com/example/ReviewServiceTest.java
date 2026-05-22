package com.example;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.BusinessException;
import com.example.common.RedisTokenUtil;
import com.example.dto.ReviewCreateDTO;
import com.example.entity.Category;
import com.example.entity.Coupon;
import com.example.entity.GroupPackageOrder;
import com.example.entity.Merchant;
import com.example.entity.SeckillOrder;
import com.example.enums.OrderStatus;
import com.example.mapper.CategoryMapper;
import com.example.mapper.CouponMapper;
import com.example.mapper.GroupPackageOrderMapper;
import com.example.mapper.MerchantMapper;
import com.example.mapper.SeckillOrderMapper;
import com.example.search.MerchantSearchIndexService;
import com.example.service.MerchantService;
import com.example.service.ReviewService;
import com.example.service.domain.MerchantSyncEventPublisher;
import com.example.vo.ReviewVO;
import com.example.dto.RegisterDTO;
import com.example.service.UserService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

/**
 * 评价模块——集成测试（H2 + Mock Redis）
 */
@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ReviewServiceTest {

    @Autowired
    private ReviewService reviewService;

    @Autowired
    private UserService userService;

    @Autowired private MerchantService merchantService;
    @Autowired private CategoryMapper categoryMapper;
    @Autowired private MerchantMapper merchantMapper;
    @Autowired private GroupPackageOrderMapper groupPackageOrderMapper;
    @Autowired private CouponMapper couponMapper;
    @Autowired private SeckillOrderMapper seckillOrderMapper;

    @MockBean
    private RedisTokenUtil redisTokenUtil;

    @MockBean
    private MerchantSyncEventPublisher merchantSyncEventPublisher;

    private static Long testUserId;
    private static final Long TEST_MERCHANT_ID = 1L;

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () ->
                "jdbc:h2:mem:testdb_review_service;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER");
    }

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
        insertUsedGroupPackageOrder(testUserId, TEST_MERCHANT_ID, 77001L);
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

    @Test
    @Order(8)
    @DisplayName("未消费核销的用户不能评价商家")
    void cannotReviewMerchantWithoutUsedOrder() {
        Long userId = registerUser("noUsedOrderReviewer", "13900002221");
        Long merchantId = createApprovedMerchant(10001L);

        ReviewCreateDTO dto = new ReviewCreateDTO();
        dto.setMerchantId(merchantId);
        dto.setRating(5);
        dto.setContent("还没消费不能评价");

        assertThrows(BusinessException.class, () -> reviewService.create(dto, userId));
    }

    @Test
    @Order(9)
    @DisplayName("用户有已使用团购订单后可以评价并联动商家评分")
    void usedGroupPackageOrderAllowsReviewAndUpdatesMerchantRating() {
        Long userId = registerUser("usedPackageReviewer", "13900002222");
        Long merchantId = createApprovedMerchant(10002L);
        insertUsedGroupPackageOrder(userId, merchantId, 88001L);

        ReviewCreateDTO dto = new ReviewCreateDTO();
        dto.setMerchantId(merchantId);
        dto.setRating(4);
        dto.setContent("核销后评价");
        ReviewVO review = reviewService.create(dto, userId);

        assertNotNull(review.getId());
        var detail = merchantService.getDetail(merchantId);
        assertEquals(1, detail.getReviewCount());
        assertEquals(4.0, detail.getAvgRating());
        verify(merchantSyncEventPublisher).publishUpsert(merchantId);
    }

    @Test
    @Order(10)
    @DisplayName("用户只有已使用秒杀券订单不能评价")
    void usedSeckillOrderDoesNotAllowReview() {
        Long userId = registerUser("usedSeckillReviewer", "13900002223");
        Long merchantId = createApprovedMerchant(10003L);
        Long couponId = insertSeckillCoupon(merchantId);
        insertUsedSeckillOrder(userId, couponId, 88002L);

        ReviewCreateDTO dto = new ReviewCreateDTO();
        dto.setMerchantId(merchantId);
        dto.setRating(5);
        dto.setContent("只有秒杀券订单不能评价");

        assertThrows(BusinessException.class, () -> reviewService.create(dto, userId));
    }

    private Long registerUser(String username, String phone) {
        RegisterDTO dto = new RegisterDTO();
        dto.setPhone(phone);
        dto.setUsername(username);
        dto.setPassword("123456");
        return userService.register(dto).getId();
    }

    private Long createApprovedMerchant(Long ownerId) {
        Category category = new Category();
        category.setName("评价测试" + UUID.randomUUID());
        category.setSortOrder(1);
        categoryMapper.insert(category);

        Merchant merchant = new Merchant();
        merchant.setName("评价资格测试店");
        merchant.setCategoryId(category.getId());
        merchant.setAddress("测试地址");
        merchant.setPhone("010-77778888");
        merchant.setCoverImage("test.jpg");
        merchant.setLatitude(new BigDecimal("39.904200"));
        merchant.setLongitude(new BigDecimal("116.407400"));
        merchant.setUserId(ownerId);
        merchant.setStatus(1);
        merchantMapper.insert(merchant);
        return merchant.getId();
    }

    private void insertUsedGroupPackageOrder(Long userId, Long merchantId, Long packageId) {
        GroupPackageOrder order = new GroupPackageOrder();
        order.setId(900000L + packageId);
        order.setPackageId(packageId);
        order.setMerchantId(merchantId);
        order.setUserId(userId);
        order.setPackageAmount(new BigDecimal("128.00"));
        order.setDiscountAmount(BigDecimal.ZERO);
        order.setPayAmount(new BigDecimal("128.00"));
        order.setStatus(OrderStatus.USED.getCode());
        groupPackageOrderMapper.insert(order);
    }

    private Long insertSeckillCoupon(Long merchantId) {
        Coupon coupon = new Coupon();
        coupon.setMerchantId(merchantId);
        coupon.setTitle("评价测试秒杀券");
        coupon.setType(1);
        coupon.setCouponType(1);
        coupon.setDiscountValue(new BigDecimal("30.00"));
        coupon.setThreshold(BigDecimal.ZERO);
        coupon.setStartTime(LocalDateTime.now().minusDays(1));
        coupon.setEndTime(LocalDateTime.now().plusDays(30));
        coupon.setStatus(1);
        coupon.setDescription("评价测试");
        couponMapper.insert(coupon);
        return coupon.getId();
    }

    private void insertUsedSeckillOrder(Long userId, Long couponId, Long orderId) {
        SeckillOrder order = new SeckillOrder();
        order.setId(orderId);
        order.setCouponId(couponId);
        order.setSeckillCouponId(99001L);
        order.setUserId(userId);
        order.setSeckillPrice(new BigDecimal("9.90"));
        order.setStatus(OrderStatus.USED.getCode());
        seckillOrderMapper.insert(order);
    }
}
