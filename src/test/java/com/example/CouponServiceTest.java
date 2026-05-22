package com.example;

import com.example.common.BusinessException;
import com.example.common.RedisTokenUtil;
import com.example.dto.CouponCreateDTO;
import com.example.service.CouponService;
import com.example.vo.CouponVO;
import com.example.dto.MerchantCreateDTO;
import com.example.mapper.CategoryMapper;
import com.example.mapper.MerchantMapper;
import com.example.service.domain.CouponDomainService;
import com.example.service.MerchantService;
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
    @Autowired private CouponDomainService couponDomainService;

    @MockBean private RedisTokenUtil redisTokenUtil;

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () ->
                "jdbc:h2:mem:testdb_coupon;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER");
    }

    private static Long testUserId;
    private static Long testMerchantId;
    private static Long testCouponId;
    private static Long testSeckillCouponId;

    @Test @Order(1) @DisplayName("准备——注册+入驻+审核")
    void setUp() {
        RegisterDTO r = new RegisterDTO(); r.setPhone("13912345678"); r.setUsername("couponuser"); r.setPassword("123456");
        testUserId = userService.register(r).getId();

        // 插入分类
        com.example.entity.Category cat = new com.example.entity.Category();
        cat.setName("美食"); cat.setSortOrder(1);
        categoryMapper.insert(cat);

        MerchantCreateDTO m = new MerchantCreateDTO();
        m.setName("优惠券测试店"); m.setCategoryId(1L); m.setAddress("测试地址"); m.setPhone("010-11112222"); m.setCoverImage("test.jpg");
        m.setLatitude(new BigDecimal("39.904200"));
        m.setLongitude(new BigDecimal("116.407400"));
        testMerchantId = merchantService.create(m, testUserId).getId();
        // 审核通过
        var merchant = merchantMapper.selectById(testMerchantId);
        merchant.setStatus(1);
        merchantMapper.updateById(merchant);
    }

    @Test @Order(2) @DisplayName("创建普通优惠券")
    void testCreateNormalCoupon() {
        CouponCreateDTO dto = new CouponCreateDTO();
        dto.setMerchantId(testMerchantId);
        dto.setTitle("满100减20代金券");
        dto.setType(1);
        dto.setCouponType(0);  // 普通券
        dto.setDiscountValue(new BigDecimal("20"));
        dto.setThreshold(new BigDecimal("100"));
        dto.setStartTime(LocalDateTime.now().minusDays(1));
        dto.setEndTime(LocalDateTime.now().plusDays(30));
        dto.setDescription("仅限堂食，不可与其他优惠叠加");

        CouponVO vo = couponService.create(dto, testUserId);
        assertNotNull(vo.getId());
        assertEquals("满100减20代金券", vo.getTitle());
        assertEquals(0, vo.getCouponType());
        assertNull(vo.getSeckillInfo()); // 普通券无秒杀信息
        testCouponId = vo.getId();
    }

    @Test @Order(3) @DisplayName("创建秒杀优惠券")
    void testCreateSeckillCoupon() {
        CouponCreateDTO dto = new CouponCreateDTO();
        dto.setMerchantId(testMerchantId);
        dto.setTitle("9.9元秒杀汉堡套餐");
        dto.setType(1);
        dto.setCouponType(1);  // 秒杀券
        dto.setDiscountValue(new BigDecimal("9.9"));
        dto.setThreshold(new BigDecimal("0"));
        dto.setStartTime(LocalDateTime.now().minusDays(1));
        dto.setEndTime(LocalDateTime.now().plusDays(7));
        dto.setDescription("限量100份，每人限抢一份");
        dto.setSeckillPrice(new BigDecimal("9.9"));
        dto.setSeckillTotalQty(100);
        dto.setSeckillStartTime(LocalDateTime.now().minusHours(1));
        dto.setSeckillEndTime(LocalDateTime.now().plusDays(3));

        CouponVO vo = couponService.create(dto, testUserId);
        assertNotNull(vo.getId());
        assertEquals(1, vo.getCouponType());
        assertNotNull(vo.getSeckillInfo()); // 秒杀券有秒杀信息
        assertEquals(0, new BigDecimal("9.9").compareTo(vo.getSeckillInfo().getSeckillPrice()));
        assertEquals(100, vo.getSeckillInfo().getTotalQty());
        assertEquals(0, vo.getSeckillInfo().getSoldQty()); // 刚创建已抢0
        testSeckillCouponId = vo.getId();
    }

    @Test @Order(4) @DisplayName("商家优惠券列表（含普通券+秒杀券）")
    void testListByMerchant() {
        List<CouponVO> list = couponService.listByMerchant(testMerchantId, null);
        assertEquals(2, list.size());
        // 验证秒杀券包含秒杀信息
        CouponVO seckillVo = list.stream().filter(v -> v.getCouponType() == 1).findFirst().orElse(null);
        assertNotNull(seckillVo);
        assertNotNull(seckillVo.getSeckillInfo());
    }

    @Test @Order(5) @DisplayName("用户领取普通优惠券")
    void testClaimNormalCoupon() {
        couponService.claim(testCouponId, testUserId);
        // 二次领取出错
        assertThrows(BusinessException.class, () -> couponService.claim(testCouponId, testUserId));
    }

    @Test @Order(6) @DisplayName("用户抢购秒杀券")
    void testClaimSeckillCoupon() {
        couponService.claim(testSeckillCouponId, testUserId);
        // 验证已抢数量增加
        List<CouponVO> list = couponService.listByMerchant(testMerchantId, testUserId);
        CouponVO seckillVo = list.stream().filter(v -> v.getCouponType() == 1).findFirst().orElse(null);
        assertNotNull(seckillVo);
        assertEquals(1, seckillVo.getSeckillInfo().getSoldQty());
        // 二次抢购出错
        assertThrows(BusinessException.class, () -> couponService.claim(testSeckillCouponId, testUserId));
    }

    @Test @Order(7) @DisplayName("我的优惠券列表（含普通券+秒杀券）")
    void testListMyCoupons() {
        List<CouponVO> list = couponService.listMyCoupons(testUserId);
        assertEquals(2, list.size());
        list.forEach(v -> assertTrue(v.getClaimed()));
        list.forEach(v -> assertEquals("优惠券测试店", v.getMerchantName()));
        list.forEach(v -> assertNotNull(v.getUserCouponId()));
        list.forEach(v -> assertEquals(0, v.getUserCouponStatus()));
    }

    @Test @Order(8) @DisplayName("我的优惠券列表能区分待使用和已使用")
    void testListMyCouponsWithUsedStatus() {
        CouponVO normalCoupon = couponService.listMyCoupons(testUserId).stream()
                .filter(v -> v.getId().equals(testCouponId))
                .findFirst()
                .orElseThrow();

        couponDomainService.consumeCoupon(normalCoupon.getUserCouponId(), testUserId);

        List<CouponVO> list = couponService.listMyCoupons(testUserId);
        CouponVO usedCoupon = list.stream()
                .filter(v -> v.getId().equals(testCouponId))
                .findFirst()
                .orElseThrow();
        CouponVO unusedCoupon = list.stream()
                .filter(v -> v.getId().equals(testSeckillCouponId))
                .findFirst()
                .orElseThrow();

        assertEquals(1, usedCoupon.getUserCouponStatus());
        assertNotNull(usedCoupon.getUsedAt());
        assertEquals(0, unusedCoupon.getUserCouponStatus());
        assertNull(unusedCoupon.getUsedAt());
    }

    @Test @Order(9) @DisplayName("删除优惠券（级联删除秒杀记录）")
    void testDelete() {
        couponService.delete(testCouponId, testUserId);
        couponService.delete(testSeckillCouponId, testUserId);
        List<CouponVO> list = couponService.listByMerchant(testMerchantId, null);
        assertEquals(0, list.size());
    }
}
