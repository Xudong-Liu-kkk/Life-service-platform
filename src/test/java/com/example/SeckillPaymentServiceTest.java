package com.example;

import com.example.dto.MerchantCreateDTO;
import com.example.dto.RegisterDTO;
import com.example.entity.SeckillOrder;
import com.example.entity.Category;
import com.example.entity.Coupon;
import com.example.entity.Merchant;
import com.example.dto.WalletRechargeDTO;
import com.example.mapper.CategoryMapper;
import com.example.mapper.CouponMapper;
import com.example.mapper.MerchantMapper;
import com.example.mapper.SeckillOrderMapper;
import com.example.mapper.UserCouponMapper;
import com.example.mapper.WalletTransactionMapper;
import com.example.service.MerchantService;
import com.example.service.SeckillService;
import com.example.service.UserService;
import com.example.service.WalletService;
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
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SeckillPaymentServiceTest {

    @Autowired private UserService userService;
    @Autowired private MerchantService merchantService;
    @Autowired private SeckillService seckillService;
    @Autowired private CategoryMapper categoryMapper;
    @Autowired private MerchantMapper merchantMapper;
    @Autowired private CouponMapper couponMapper;
    @Autowired private SeckillOrderMapper seckillOrderMapper;
    @Autowired private UserCouponMapper userCouponMapper;
    @Autowired private WalletService walletService;
    @Autowired private WalletTransactionMapper walletTransactionMapper;

    @MockBean private com.example.common.RedisTokenUtil redisTokenUtil;

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () ->
                "jdbc:h2:mem:testdb_seckill_payment;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER");
    }

    @Test
    @DisplayName("钱包支付待支付订单后扣款发券，重复支付不重复扣款发券")
    void payPendingOrderDebitsWalletAndIssuesCouponOnce() {
        SeckillOrder order = buildOrder(91001L, 1001L, 2001L, 3001L, 0);
        seckillOrderMapper.insert(order);
        recharge(order.getUserId(), "20.00");

        assertEquals("支付成功", seckillService.payOrder(order.getId(), order.getUserId()));
        assertEquals(1, seckillOrderMapper.selectById(order.getId()).getStatus());
        assertEquals(1, userCouponMapper.findByUserId(order.getUserId()).size());
        assertEquals(0, new BigDecimal("10.10").compareTo(walletService.getWallet(order.getUserId()).getBalance()));
        assertEquals(2L, walletTransactionMapper.selectCount(null));

        assertEquals("订单已支付", seckillService.payOrder(order.getId(), order.getUserId()));
        assertEquals(1, userCouponMapper.findByUserId(order.getUserId()).size());
        assertEquals(0, new BigDecimal("10.10").compareTo(walletService.getWallet(order.getUserId()).getBalance()));
        assertEquals(2L, walletTransactionMapper.selectCount(null));
    }

    @Test
    @DisplayName("支付已取消订单会转为已退款")
    void payCancelledOrderRefunds() {
        SeckillOrder order = buildOrder(91002L, 1002L, 2002L, 3002L, 2);
        seckillOrderMapper.insert(order);

        assertEquals("订单已超时取消，已为你退款", seckillService.payOrder(order.getId(), order.getUserId()));
        assertEquals(3, seckillOrderMapper.selectById(order.getId()).getStatus());
        assertEquals(0, userCouponMapper.findByUserId(order.getUserId()).size());
    }

    @Test
    @DisplayName("秒杀券是优惠券，不进入商家到店核销订单")
    void merchantSeckillOrdersAreNotStoreVerificationOrders() {
        Long buyerId = registerUser("seckillMerchantBuyer", "13900000101");
        Long merchantOwnerId = registerUser("seckillMerchantOwner", "13900000102");
        Long otherMerchantOwnerId = registerUser("seckillOtherMerchantOwner", "13900000103");
        Long merchantId = createApprovedMerchant(merchantOwnerId);
        Long otherMerchantId = createApprovedMerchant(otherMerchantOwnerId);
        Long couponId = createSeckillCoupon(merchantId, "本店秒杀券");
        Long otherCouponId = createSeckillCoupon(otherMerchantId, "其他商家秒杀券");

        SeckillOrder ownedOrder = buildOrder(92001L, couponId, 30001L, buyerId, 0);
        SeckillOrder otherOrder = buildOrder(92002L, otherCouponId, 30002L, buyerId, 0);
        seckillOrderMapper.insert(ownedOrder);
        seckillOrderMapper.insert(otherOrder);

        var orders = seckillService.listMerchantOrders(merchantId, merchantOwnerId);

        assertEquals(0, orders.size());
        assertThrows(RuntimeException.class, () -> seckillService.listMerchantOrders(merchantId, otherMerchantOwnerId));
    }

    @Test
    @DisplayName("商家不能核销秒杀券订单")
    void merchantCannotVerifySeckillOrderByCode() {
        Long buyerId = registerUser("seckillVerifyBuyer", "13900000111");
        Long merchantOwnerId = registerUser("seckillVerifyOwner", "13900000112");
        Long merchantId = createApprovedMerchant(merchantOwnerId);
        Long couponId = createSeckillCoupon(merchantId, "可核销秒杀券");
        SeckillOrder order = buildOrder(93001L, couponId, 31001L, buyerId, 1);
        seckillOrderMapper.insert(order);

        assertThrows(RuntimeException.class, () -> seckillService.verifyOrderByCode(String.valueOf(order.getId()), merchantOwnerId));
        assertEquals(1, seckillOrderMapper.selectById(order.getId()).getStatus());
    }

    @Test
    @DisplayName("商家不能核销其他商家的秒杀订单")
    void merchantCannotVerifyOtherMerchantSeckillOrder() {
        Long buyerId = registerUser("seckillVerifyOtherBuyer", "13900000121");
        Long merchantOwnerId = registerUser("seckillVerifyOtherOwner", "13900000122");
        Long otherMerchantOwnerId = registerUser("seckillVerifyOtherMerchantOwner", "13900000123");
        Long merchantId = createApprovedMerchant(merchantOwnerId);
        createApprovedMerchant(otherMerchantOwnerId);
        Long couponId = createSeckillCoupon(merchantId, "不可跨店核销秒杀券");
        SeckillOrder order = buildOrder(93002L, couponId, 31002L, buyerId, 1);
        seckillOrderMapper.insert(order);

        assertThrows(RuntimeException.class, () -> seckillService.verifyOrderByCode(String.valueOf(order.getId()), otherMerchantOwnerId));
        assertEquals(1, seckillOrderMapper.selectById(order.getId()).getStatus());
    }

    private SeckillOrder buildOrder(Long orderId, Long couponId, Long seckillCouponId, Long userId, Integer status) {
        SeckillOrder order = new SeckillOrder();
        order.setId(orderId);
        order.setCouponId(couponId);
        order.setSeckillCouponId(seckillCouponId);
        order.setUserId(userId);
        order.setSeckillPrice(new BigDecimal("9.90"));
        order.setStatus(status);
        return order;
    }

    private void recharge(Long userId, String amount) {
        WalletRechargeDTO dto = new WalletRechargeDTO();
        dto.setAmount(new BigDecimal(amount));
        walletService.recharge(userId, dto);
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
        category.setName("秒杀订单测试" + UUID.randomUUID());
        category.setSortOrder(1);
        categoryMapper.insert(category);

        MerchantCreateDTO dto = new MerchantCreateDTO();
        dto.setName("秒杀订单测试店");
        dto.setCategoryId(category.getId());
        dto.setAddress("测试地址");
        dto.setPhone("010-55556666");
        dto.setCoverImage("test.jpg");
        dto.setLatitude(new BigDecimal("39.904200"));
        dto.setLongitude(new BigDecimal("116.407400"));
        Long merchantId = merchantService.create(dto, ownerId).getId();
        Merchant merchant = merchantMapper.selectById(merchantId);
        merchant.setStatus(1);
        merchantMapper.updateById(merchant);
        return merchantId;
    }

    private Long createSeckillCoupon(Long merchantId, String title) {
        Coupon coupon = new Coupon();
        coupon.setMerchantId(merchantId);
        coupon.setTitle(title);
        coupon.setType(1);
        coupon.setCouponType(1);
        coupon.setDiscountValue(new BigDecimal("30.00"));
        coupon.setThreshold(BigDecimal.ZERO);
        coupon.setStartTime(LocalDateTime.now().minusDays(1));
        coupon.setEndTime(LocalDateTime.now().plusDays(30));
        coupon.setStatus(1);
        coupon.setDescription("秒杀券");
        couponMapper.insert(coupon);
        return coupon.getId();
    }
}
