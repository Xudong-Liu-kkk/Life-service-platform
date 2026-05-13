package com.example;

import com.example.common.BusinessException;
import com.example.common.RedisTokenUtil;
import com.example.module.coupon.dto.CouponCreateDTO;
import com.example.module.coupon.service.CouponService;
import com.example.module.coupon.vo.CouponVO;
import com.example.module.merchant.dto.MerchantCreateDTO;
import com.example.module.merchant.mapper.CategoryMapper;
import com.example.module.merchant.mapper.MerchantMapper;
import com.example.module.merchant.service.MerchantService;
import com.example.module.user.dto.RegisterDTO;
import com.example.module.user.service.UserService;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CouponServiceTest {

    @Autowired private CouponService couponService;
    @Autowired private UserService userService;
    @Autowired private MerchantService merchantService;
    @Autowired private MerchantMapper merchantMapper;
    @Autowired private CategoryMapper categoryMapper;

    @MockBean private RedisTokenUtil redisTokenUtil;

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () ->
                "jdbc:h2:mem:testdb_coupon;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER");
    }

    private static Long testUserId;
    private static Long testMerchantId;
    private static Long testCouponId;

    @Test @Order(1) @DisplayName("准备——注册+入驻+审核")
    void setUp() {
        RegisterDTO r = new RegisterDTO(); r.setPhone("13912345678"); r.setUsername("couponuser"); r.setPassword("123456");
        testUserId = userService.register(r).getId();

        // 插入分类
        com.example.module.merchant.entity.Category cat = new com.example.module.merchant.entity.Category();
        cat.setName("美食"); cat.setSortOrder(1);
        categoryMapper.insert(cat);

        MerchantCreateDTO m = new MerchantCreateDTO();
        m.setName("优惠券测试店"); m.setCategoryId(1L); m.setAddress("测试地址"); m.setPhone("010-11112222");
        testMerchantId = merchantService.create(m, testUserId).getId();
        // 审核通过
        var merchant = merchantMapper.selectById(testMerchantId);
        merchant.setStatus(1);
        merchantMapper.updateById(merchant);
    }

    @Test @Order(2) @DisplayName("创建优惠券")
    void testCreateCoupon() {
        CouponCreateDTO dto = new CouponCreateDTO();
        dto.setMerchantId(testMerchantId);
        dto.setTitle("满100减20代金券");
        dto.setType(1);
        dto.setDiscountValue(new BigDecimal("20"));
        dto.setThreshold(new BigDecimal("100"));
        dto.setTotalQty(100);
        dto.setStartTime(LocalDateTime.now().minusDays(1));
        dto.setEndTime(LocalDateTime.now().plusDays(30));
        dto.setDescription("仅限堂食，不可与其他优惠叠加");

        CouponVO vo = couponService.create(dto, testUserId);
        assertNotNull(vo.getId());
        assertEquals("满100减20代金券", vo.getTitle());
        testCouponId = vo.getId();
    }

    @Test @Order(3) @DisplayName("商家优惠券列表")
    void testListByMerchant() {
        List<CouponVO> list = couponService.listByMerchant(testMerchantId);
        assertEquals(1, list.size());
        assertEquals(testCouponId, list.get(0).getId());
    }

    @Test @Order(4) @DisplayName("用户领取优惠券")
    void testClaim() {
        couponService.claim(testCouponId, testUserId);
        // 二次领取出错
        assertThrows(BusinessException.class, () -> couponService.claim(testCouponId, testUserId));
    }

    @Test @Order(5) @DisplayName("我的优惠券列表")
    void testListMyCoupons() {
        List<CouponVO> list = couponService.listMyCoupons(testUserId);
        assertEquals(1, list.size());
        assertTrue(list.get(0).getClaimed());
    }

    @Test @Order(6) @DisplayName("删除优惠券")
    void testDelete() {
        couponService.delete(testCouponId, testUserId);
        List<CouponVO> list = couponService.listByMerchant(testMerchantId);
        assertEquals(0, list.size());
    }
}
