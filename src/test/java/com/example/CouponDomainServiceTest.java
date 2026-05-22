package com.example;

import com.example.common.BusinessException;
import com.example.dto.MerchantCreateDTO;
import com.example.dto.RegisterDTO;
import com.example.entity.Category;
import com.example.entity.Coupon;
import com.example.entity.Merchant;
import com.example.entity.UserCoupon;
import com.example.mapper.CategoryMapper;
import com.example.mapper.CouponMapper;
import com.example.mapper.MerchantMapper;
import com.example.mapper.UserCouponMapper;
import com.example.service.MerchantService;
import com.example.service.UserService;
import com.example.service.domain.CouponDomainService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CouponDomainServiceTest {

    @Autowired private UserService userService;
    @Autowired private MerchantService merchantService;
    @Autowired private CouponDomainService couponDomainService;
    @Autowired private CategoryMapper categoryMapper;
    @Autowired private MerchantMapper merchantMapper;
    @Autowired private CouponMapper couponMapper;
    @Autowired private UserCouponMapper userCouponMapper;

    @MockBean private com.example.common.RedisTokenUtil redisTokenUtil;

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () ->
                "jdbc:h2:mem:testdb_coupon_domain;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER");
    }

    @Test
    @DisplayName("优惠券领域服务返回当前商家当前金额可用的普通券和秒杀券")
    void findUsableCouponsIncludesNormalAndSeckillCoupons() {
        Long userId = registerUser("couponDomainBuyer", "13600000001");
        Long ownerId = registerUser("couponDomainOwner", "13600000002");
        Long merchantId = createApprovedMerchant(ownerId);
        Long normalUserCouponId = createClaimedCoupon(userId, merchantId, 0, "普通20元券", "20.00", "100.00");
        Long seckillUserCouponId = createClaimedCoupon(userId, merchantId, 1, "秒杀30元券", "30.00", "100.00");
        createClaimedCoupon(userId, merchantId, 0, "门槛过高券", "50.00", "200.00");

        var usableCoupons = couponDomainService.findUsableCoupons(userId, merchantId, new BigDecimal("128.00"));

        assertEquals(2, usableCoupons.size());
        assertEquals(normalUserCouponId, usableCoupons.get(0).getId());
        assertEquals(seckillUserCouponId, usableCoupons.get(1).getId());
    }

    @Test
    @DisplayName("校验可用优惠券会返回券规则，使用后可退回")
    void validateConsumeAndRestoreCoupon() {
        Long userId = registerUser("couponDomainUseBuyer", "13600000003");
        Long ownerId = registerUser("couponDomainUseOwner", "13600000004");
        Long merchantId = createApprovedMerchant(ownerId);
        Long userCouponId = createClaimedCoupon(userId, merchantId, 1, "秒杀30元券", "30.00", "100.00");

        Coupon coupon = couponDomainService.validateUsableCoupon(userCouponId, userId, merchantId, new BigDecimal("128.00"));
        assertEquals("秒杀30元券", coupon.getTitle());

        couponDomainService.consumeCoupon(userCouponId, userId);
        UserCoupon used = userCouponMapper.selectById(userCouponId);
        assertEquals(1, used.getStatus());
        assertNotNull(used.getUsedAt());

        couponDomainService.restoreCoupon(userCouponId, userId);
        UserCoupon restored = userCouponMapper.selectById(userCouponId);
        assertEquals(0, restored.getStatus());
        assertEquals(null, restored.getUsedAt());
    }

    @Test
    @DisplayName("不可用优惠券会被拒绝")
    void validateRejectsWrongMerchantCoupon() {
        Long userId = registerUser("couponDomainWrongBuyer", "13600000005");
        Long ownerId = registerUser("couponDomainWrongOwner", "13600000006");
        Long otherOwnerId = registerUser("couponDomainOtherOwner", "13600000007");
        Long merchantId = createApprovedMerchant(ownerId);
        Long otherMerchantId = createApprovedMerchant(otherOwnerId);
        Long userCouponId = createClaimedCoupon(userId, otherMerchantId, 0, "其他商家券", "20.00", "100.00");

        assertThrows(BusinessException.class,
                () -> couponDomainService.validateUsableCoupon(userCouponId, userId, merchantId, new BigDecimal("128.00")));
    }

    private Long registerUser(String username, String phone) {
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername(username);
        dto.setPhone(phone);
        dto.setPassword("123456");
        return userService.register(dto).getId();
    }

    private Long createApprovedMerchant(Long ownerId) {
        Category category = new Category();
        category.setName("优惠券领域测试" + UUID.randomUUID());
        category.setSortOrder(1);
        categoryMapper.insert(category);

        MerchantCreateDTO dto = new MerchantCreateDTO();
        dto.setName("优惠券领域测试店");
        dto.setCategoryId(category.getId());
        dto.setAddress("测试地址");
        dto.setPhone("010-66667777");
        dto.setCoverImage("test.jpg");
        dto.setLatitude(new BigDecimal("39.904200"));
        dto.setLongitude(new BigDecimal("116.407400"));
        Long merchantId = merchantService.create(dto, ownerId).getId();
        Merchant merchant = merchantMapper.selectById(merchantId);
        merchant.setStatus(1);
        merchantMapper.updateById(merchant);
        return merchantId;
    }

    private Long createClaimedCoupon(Long userId, Long merchantId, Integer couponType,
                                     String title, String amount, String threshold) {
        Coupon coupon = new Coupon();
        coupon.setMerchantId(merchantId);
        coupon.setTitle(title);
        coupon.setType(1);
        coupon.setCouponType(couponType);
        coupon.setDiscountValue(new BigDecimal(amount));
        coupon.setThreshold(new BigDecimal(threshold));
        coupon.setStartTime(LocalDateTime.now().minusDays(1));
        coupon.setEndTime(LocalDateTime.now().plusDays(30));
        coupon.setStatus(1);
        coupon.setDescription("领域服务测试券");
        couponMapper.insert(coupon);

        UserCoupon userCoupon = new UserCoupon();
        userCoupon.setUserId(userId);
        userCoupon.setCouponId(coupon.getId());
        userCoupon.setStatus(0);
        userCoupon.setCode(UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        userCouponMapper.insert(userCoupon);
        return userCoupon.getId();
    }
}
