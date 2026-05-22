package com.example;

import com.example.dto.GroupPackageCreateDTO;
import com.example.dto.GroupPackageOrderCreateDTO;
import com.example.dto.GroupPackageOrderPayDTO;
import com.example.dto.MerchantCreateDTO;
import com.example.dto.RegisterDTO;
import com.example.dto.WalletRechargeDTO;
import com.example.entity.Category;
import com.example.entity.Coupon;
import com.example.entity.GroupPackage;
import com.example.entity.Merchant;
import com.example.entity.UserCoupon;
import com.example.mapper.CategoryMapper;
import com.example.mapper.CouponMapper;
import com.example.mapper.GroupPackageMapper;
import com.example.mapper.GroupPackageOrderMapper;
import com.example.mapper.MerchantMapper;
import com.example.mapper.UserCouponMapper;
import com.example.mapper.WalletTransactionMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.service.GroupPackageService;
import com.example.service.MerchantService;
import com.example.service.UserService;
import com.example.service.WalletService;
import com.example.vo.GroupPackageOrderVO;
import com.example.vo.GroupPackageVO;
import com.example.vo.WalletVO;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class GroupPackageWalletServiceTest {

    @Autowired private UserService userService;
    @Autowired private MerchantService merchantService;
    @Autowired private GroupPackageService groupPackageService;
    @Autowired private WalletService walletService;
    @Autowired private CategoryMapper categoryMapper;
    @Autowired private MerchantMapper merchantMapper;
    @Autowired private CouponMapper couponMapper;
    @Autowired private GroupPackageMapper groupPackageMapper;
    @Autowired private UserCouponMapper userCouponMapper;
    @Autowired private GroupPackageOrderMapper groupPackageOrderMapper;
    @Autowired private WalletTransactionMapper walletTransactionMapper;

    @MockBean private com.example.common.RedisTokenUtil redisTokenUtil;

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () ->
                "jdbc:h2:mem:testdb_group_package_wallet;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER");
    }

    @Test
    @DisplayName("用户充值钱包后，可用商家优惠券抵扣并钱包支付团购套餐订单")
    void payPackageOrderWithWalletAndCoupon() {
        Long userId = registerUser("buyer", "13800000001");
        Long merchantOwnerId = registerUser("merchantOwner", "13800000002");
        Long merchantId = createApprovedMerchant(merchantOwnerId);
        Long userCouponId = createClaimedCoupon(userId, merchantId);

        GroupPackageCreateDTO createDTO = new GroupPackageCreateDTO();
        createDTO.setMerchantId(merchantId);
        createDTO.setTitle("双人火锅套餐");
        createDTO.setContent("锅底1份，荤菜4份，素菜4份");
        createDTO.setOriginalPrice(new BigDecimal("198.00"));
        createDTO.setSalePrice(new BigDecimal("128.00"));
        createDTO.setStock(10);
        createDTO.setStartTime(LocalDateTime.now().minusDays(1));
        createDTO.setEndTime(LocalDateTime.now().plusDays(30));

        GroupPackageVO groupPackage = groupPackageService.create(createDTO, merchantOwnerId);
        assertNotNull(groupPackage.getId());

        GroupPackageOrderVO pendingOrder = groupPackageService.createOrder(groupPackage.getId(), userId);
        assertEquals(0, pendingOrder.getStatus());
        assertEquals(0, new BigDecimal("128.00").compareTo(pendingOrder.getPayAmount()));

        WalletRechargeDTO rechargeDTO = new WalletRechargeDTO();
        rechargeDTO.setAmount(new BigDecimal("150.00"));
        WalletVO walletAfterRecharge = walletService.recharge(userId, rechargeDTO);
        assertEquals(0, new BigDecimal("150.00").compareTo(walletAfterRecharge.getBalance()));

        GroupPackageOrderPayDTO payDTO = new GroupPackageOrderPayDTO();
        payDTO.setUserCouponId(userCouponId);
        GroupPackageOrderVO paidOrder = groupPackageService.payOrder(pendingOrder.getId(), userId, payDTO);

        assertEquals(1, paidOrder.getStatus());
        assertEquals(0, new BigDecimal("20.00").compareTo(paidOrder.getDiscountAmount()));
        assertEquals(0, new BigDecimal("108.00").compareTo(paidOrder.getPayAmount()));
        assertEquals(0, new BigDecimal("42.00").compareTo(walletService.getWallet(userId).getBalance()));
        assertEquals(1, userCouponMapper.selectById(payDTO.getUserCouponId()).getStatus());
        assertEquals(1, groupPackageOrderMapper.selectById(pendingOrder.getId()).getStatus());
    }

    @Test
    @DisplayName("秒杀券支付后作为优惠券抵扣团购套餐")
    void paidSeckillCouponCanDiscountGroupPackageOrder() {
        Long userId = registerUser("seckillCouponBuyer", "13800000421");
        Long merchantOwnerId = registerUser("seckillCouponOwner", "13800000422");
        Long merchantId = createApprovedMerchant(merchantOwnerId);
        Long userCouponId = createClaimedCoupon(userId, merchantId, 1, "秒杀30元代金券", "30.00");
        GroupPackageVO groupPackage = createPackage(merchantId, merchantOwnerId, "秒杀券可抵扣套餐");

        var usableCoupons = groupPackageService.listUsableCouponsByPackage(groupPackage.getId(), userId);

        assertEquals(1, usableCoupons.size());
        assertEquals(userCouponId, usableCoupons.get(0).getUserCouponId());
        assertEquals(1, usableCoupons.get(0).getCouponType());

        WalletRechargeDTO rechargeDTO = new WalletRechargeDTO();
        rechargeDTO.setAmount(new BigDecimal("150.00"));
        walletService.recharge(userId, rechargeDTO);

        GroupPackageOrderVO order = groupPackageService.createOrder(groupPackage.getId(), userId);
        GroupPackageOrderPayDTO payDTO = new GroupPackageOrderPayDTO();
        payDTO.setUserCouponId(userCouponId);
        GroupPackageOrderVO paidOrder = groupPackageService.payOrder(order.getId(), userId, payDTO);

        assertEquals(1, paidOrder.getStatus());
        assertEquals(0, new BigDecimal("30.00").compareTo(paidOrder.getDiscountAmount()));
        assertEquals(0, new BigDecimal("98.00").compareTo(paidOrder.getPayAmount()));
        assertEquals(1, userCouponMapper.selectById(userCouponId).getStatus());
    }

    @Test
    @DisplayName("创建团购订单时会锁定已选择优惠券和应付金额，支付后才核销优惠券")
    void createPackageOrderLocksSelectedCouponUntilPayment() {
        Long userId = registerUser("lockCouponBuyer", "13800000401");
        Long merchantOwnerId = registerUser("lockCouponOwner", "13800000402");
        Long merchantId = createApprovedMerchant(merchantOwnerId);
        Long userCouponId = createClaimedCoupon(userId, merchantId);
        GroupPackageVO groupPackage = createPackage(merchantId, merchantOwnerId, "锁定优惠套餐");

        GroupPackageOrderCreateDTO createDTO = new GroupPackageOrderCreateDTO();
        createDTO.setUserCouponId(userCouponId);
        GroupPackageOrderVO pendingOrder = groupPackageService.createOrder(groupPackage.getId(), userId, createDTO);

        assertEquals(userCouponId, pendingOrder.getUserCouponId());
        assertEquals(0, new BigDecimal("20.00").compareTo(pendingOrder.getDiscountAmount()));
        assertEquals(0, new BigDecimal("108.00").compareTo(pendingOrder.getPayAmount()));
        assertEquals(0, userCouponMapper.selectById(userCouponId).getStatus());

        WalletRechargeDTO rechargeDTO = new WalletRechargeDTO();
        rechargeDTO.setAmount(new BigDecimal("150.00"));
        walletService.recharge(userId, rechargeDTO);
        groupPackageService.payOrder(pendingOrder.getId(), userId, new GroupPackageOrderPayDTO());

        assertEquals(1, userCouponMapper.selectById(userCouponId).getStatus());
        assertEquals(0, new BigDecimal("42.00").compareTo(walletService.getWallet(userId).getBalance()));
    }

    @Test
    @DisplayName("确认订单页可以按套餐ID读取可售团购套餐详情")
    void getPackageReturnsAvailablePackageDetail() {
        Long merchantOwnerId = registerUser("packageDetailOwner", "13800000411");
        Long merchantId = createApprovedMerchant(merchantOwnerId);
        GroupPackageVO createdPackage = createPackage(merchantId, merchantOwnerId, "确认页套餐");

        GroupPackageVO detail = groupPackageService.getPackage(createdPackage.getId());

        assertEquals(createdPackage.getId(), detail.getId());
        assertEquals(merchantId, detail.getMerchantId());
        assertEquals("确认页套餐", detail.getTitle());
        assertEquals(0, new BigDecimal("128.00").compareTo(detail.getSalePrice()));
    }

    @Test
    @DisplayName("我的团购订单只返回当前用户订单并按创建时间倒序")
    void listMyPackageOrdersReturnsCurrentUserOrdersNewestFirst() {
        Long userId = registerUser("buyerList", "13800000101");
        Long otherUserId = registerUser("otherBuyerList", "13800000102");
        Long merchantOwnerId = registerUser("merchantListOwner", "13800000103");
        Long merchantId = createApprovedMerchant(merchantOwnerId);

        GroupPackageVO firstPackage = createPackage(merchantId, merchantOwnerId, "工作日双人套餐");
        GroupPackageVO secondPackage = createPackage(merchantId, merchantOwnerId, "周末家庭套餐");
        GroupPackageVO otherPackage = createPackage(merchantId, merchantOwnerId, "他人订单套餐");

        GroupPackageOrderVO firstOrder = groupPackageService.createOrder(firstPackage.getId(), userId);
        GroupPackageOrderVO secondOrder = groupPackageService.createOrder(secondPackage.getId(), userId);
        groupPackageService.createOrder(otherPackage.getId(), otherUserId);

        var orders = groupPackageService.listOrders(userId);

        assertEquals(2, orders.size());
        assertEquals(secondOrder.getId(), orders.get(0).getId());
        assertEquals(firstOrder.getId(), orders.get(1).getId());
        assertTrue(orders.stream().allMatch(order -> order.getMerchantId().equals(merchantId)));
    }

    @Test
    @DisplayName("商家团购订单只返回当前商家的订单")
    void listMerchantPackageOrdersReturnsOnlyOwnedMerchantOrders() {
        Long buyerId = registerUser("merchantOrderBuyer", "13800000111");
        Long merchantOwnerId = registerUser("merchantOrderOwner", "13800000112");
        Long otherMerchantOwnerId = registerUser("merchantOrderOtherOwner", "13800000113");
        Long merchantId = createApprovedMerchant(merchantOwnerId);
        Long otherMerchantId = createApprovedMerchant(otherMerchantOwnerId);

        GroupPackageVO ownedPackage = createPackage(merchantId, merchantOwnerId, "本店套餐订单");
        GroupPackageVO otherPackage = createPackage(otherMerchantId, otherMerchantOwnerId, "其他商家套餐订单");
        GroupPackageOrderVO ownedOrder = groupPackageService.createOrder(ownedPackage.getId(), buyerId);
        groupPackageService.createOrder(otherPackage.getId(), buyerId);

        var orders = groupPackageService.listMerchantOrders(merchantId, merchantOwnerId);

        assertEquals(1, orders.size());
        assertEquals(ownedOrder.getId(), orders.get(0).getId());
        assertEquals(merchantId, orders.get(0).getMerchantId());
        assertThrows(RuntimeException.class, () -> groupPackageService.listMerchantOrders(merchantId, otherMerchantOwnerId));
    }

    @Test
    @DisplayName("商家可以核销本店已支付团购订单")
    void merchantCanVerifyPaidPackageOrder() {
        Long buyerId = registerUser("verifyBuyer", "13800000301");
        Long merchantOwnerId = registerUser("verifyOwner", "13800000302");
        Long merchantId = createApprovedMerchant(merchantOwnerId);
        GroupPackageVO groupPackage = createPackage(merchantId, merchantOwnerId, "可核销套餐");
        GroupPackageOrderVO order = groupPackageService.createOrder(groupPackage.getId(), buyerId);

        WalletRechargeDTO rechargeDTO = new WalletRechargeDTO();
        rechargeDTO.setAmount(new BigDecimal("150.00"));
        walletService.recharge(buyerId, rechargeDTO);
        groupPackageService.payOrder(order.getId(), buyerId, new GroupPackageOrderPayDTO());

        GroupPackageOrderVO usedOrder = groupPackageService.verifyOrder(order.getId(), merchantOwnerId);

        assertEquals(4, usedOrder.getStatus());
        assertEquals(4, groupPackageOrderMapper.selectById(order.getId()).getStatus());
    }

    @Test
    @DisplayName("商家可以通过核销码核销本店已支付团购订单")
    void merchantCanVerifyPaidPackageOrderByCode() {
        Long buyerId = registerUser("verifyCodeBuyer", "13800000341");
        Long merchantOwnerId = registerUser("verifyCodeOwner", "13800000342");
        Long merchantId = createApprovedMerchant(merchantOwnerId);
        GroupPackageVO groupPackage = createPackage(merchantId, merchantOwnerId, "核销码套餐");
        GroupPackageOrderVO order = groupPackageService.createOrder(groupPackage.getId(), buyerId);

        WalletRechargeDTO rechargeDTO = new WalletRechargeDTO();
        rechargeDTO.setAmount(new BigDecimal("150.00"));
        walletService.recharge(buyerId, rechargeDTO);
        groupPackageService.payOrder(order.getId(), buyerId, new GroupPackageOrderPayDTO());

        GroupPackageOrderVO usedOrder = groupPackageService.verifyOrderByCode(String.valueOf(order.getId()), merchantOwnerId);

        assertEquals(order.getId(), usedOrder.getId());
        assertEquals(4, usedOrder.getStatus());
        assertEquals(String.valueOf(order.getId()), usedOrder.getVerifyCode());
    }

    @Test
    @DisplayName("商家不能核销其他商家的订单")
    void merchantCannotVerifyOtherMerchantOrder() {
        Long buyerId = registerUser("verifyOtherBuyer", "13800000311");
        Long merchantOwnerId = registerUser("verifyOtherOwner", "13800000312");
        Long otherMerchantOwnerId = registerUser("verifyOtherMerchantOwner", "13800000313");
        Long merchantId = createApprovedMerchant(merchantOwnerId);
        createApprovedMerchant(otherMerchantOwnerId);
        GroupPackageVO groupPackage = createPackage(merchantId, merchantOwnerId, "不可跨店核销套餐");
        GroupPackageOrderVO order = groupPackageService.createOrder(groupPackage.getId(), buyerId);

        WalletRechargeDTO rechargeDTO = new WalletRechargeDTO();
        rechargeDTO.setAmount(new BigDecimal("150.00"));
        walletService.recharge(buyerId, rechargeDTO);
        groupPackageService.payOrder(order.getId(), buyerId, new GroupPackageOrderPayDTO());

        assertThrows(RuntimeException.class, () -> groupPackageService.verifyOrder(order.getId(), otherMerchantOwnerId));
        assertEquals(1, groupPackageOrderMapper.selectById(order.getId()).getStatus());
    }

    @Test
    @DisplayName("取消待支付团购订单会释放套餐库存")
    void cancelPendingPackageOrderRestoresStock() {
        Long userId = registerUser("cancelPendingBuyer", "13800000201");
        Long merchantOwnerId = registerUser("cancelPendingOwner", "13800000202");
        Long merchantId = createApprovedMerchant(merchantOwnerId);
        GroupPackageVO groupPackage = createPackage(merchantId, merchantOwnerId, "可取消待支付套餐");

        GroupPackageOrderVO order = groupPackageService.createOrder(groupPackage.getId(), userId);
        GroupPackage afterCreate = groupPackageMapper.selectById(groupPackage.getId());
        assertEquals(9, afterCreate.getStock());
        assertEquals(1, afterCreate.getSoldCount());

        GroupPackageOrderVO cancelled = groupPackageService.cancelOrder(order.getId(), userId);

        assertEquals(2, cancelled.getStatus());
        GroupPackage afterCancel = groupPackageMapper.selectById(groupPackage.getId());
        assertEquals(10, afterCancel.getStock());
        assertEquals(0, afterCancel.getSoldCount());
    }

    @Test
    @DisplayName("取消已支付团购订单会退款、释放库存并写入退款流水")
    void cancelPaidPackageOrderRefundsWalletAndRestoresStock() {
        Long userId = registerUser("refundBuyer", "13800000211");
        Long merchantOwnerId = registerUser("refundOwner", "13800000212");
        Long merchantId = createApprovedMerchant(merchantOwnerId);
        Long userCouponId = createClaimedCoupon(userId, merchantId);
        GroupPackageVO groupPackage = createPackage(merchantId, merchantOwnerId, "可退款套餐");
        GroupPackageOrderVO order = groupPackageService.createOrder(groupPackage.getId(), userId);

        WalletRechargeDTO rechargeDTO = new WalletRechargeDTO();
        rechargeDTO.setAmount(new BigDecimal("150.00"));
        walletService.recharge(userId, rechargeDTO);
        GroupPackageOrderPayDTO payDTO = new GroupPackageOrderPayDTO();
        payDTO.setUserCouponId(userCouponId);
        GroupPackageOrderVO paidOrder = groupPackageService.payOrder(order.getId(), userId, payDTO);
        assertEquals(1, paidOrder.getStatus());

        GroupPackageOrderVO refunded = groupPackageService.cancelOrder(order.getId(), userId);

        assertEquals(3, refunded.getStatus());
        assertEquals(0, new BigDecimal("150.00").compareTo(walletService.getWallet(userId).getBalance()));
        assertEquals(0, userCouponMapper.selectById(payDTO.getUserCouponId()).getStatus());
        var refundTransactions = walletTransactionMapper.selectList(new LambdaQueryWrapper<com.example.entity.WalletTransaction>()
                .eq(com.example.entity.WalletTransaction::getUserId, userId)
                .eq(com.example.entity.WalletTransaction::getOrderId, order.getId())
                .eq(com.example.entity.WalletTransaction::getType, 3));
        assertEquals(1, refundTransactions.size());
        GroupPackage afterRefund = groupPackageMapper.selectById(groupPackage.getId());
        assertEquals(10, afterRefund.getStock());
        assertEquals(0, afterRefund.getSoldCount());
    }

    @Test
    @DisplayName("待支付团购订单超时后会取消并释放套餐库存")
    void timeoutPendingPackageOrderCancelsAndRestoresStock() {
        Long userId = registerUser("timeoutBuyer", "13800000321");
        Long merchantOwnerId = registerUser("timeoutOwner", "13800000322");
        Long merchantId = createApprovedMerchant(merchantOwnerId);
        GroupPackageVO groupPackage = createPackage(merchantId, merchantOwnerId, "会超时套餐");
        GroupPackageOrderVO order = groupPackageService.createOrder(groupPackage.getId(), userId);

        groupPackageService.cancelExpiredOrder(order.getId());

        assertEquals(2, groupPackageOrderMapper.selectById(order.getId()).getStatus());
        GroupPackage afterTimeout = groupPackageMapper.selectById(groupPackage.getId());
        assertEquals(10, afterTimeout.getStock());
        assertEquals(0, afterTimeout.getSoldCount());
    }

    @Test
    @DisplayName("已支付团购订单不会被超时消息取消")
    void timeoutPaidPackageOrderDoesNotCancelOrRestoreStock() {
        Long userId = registerUser("timeoutPaidBuyer", "13800000331");
        Long merchantOwnerId = registerUser("timeoutPaidOwner", "13800000332");
        Long merchantId = createApprovedMerchant(merchantOwnerId);
        GroupPackageVO groupPackage = createPackage(merchantId, merchantOwnerId, "已支付不超时套餐");
        GroupPackageOrderVO order = groupPackageService.createOrder(groupPackage.getId(), userId);

        WalletRechargeDTO rechargeDTO = new WalletRechargeDTO();
        rechargeDTO.setAmount(new BigDecimal("150.00"));
        walletService.recharge(userId, rechargeDTO);
        groupPackageService.payOrder(order.getId(), userId, new GroupPackageOrderPayDTO());

        groupPackageService.cancelExpiredOrder(order.getId());

        assertEquals(1, groupPackageOrderMapper.selectById(order.getId()).getStatus());
        GroupPackage afterTimeout = groupPackageMapper.selectById(groupPackage.getId());
        assertEquals(9, afterTimeout.getStock());
        assertEquals(1, afterTimeout.getSoldCount());
    }

    @Test
    @DisplayName("用户不能取消他人的团购订单")
    void cannotCancelOtherUserPackageOrder() {
        Long userId = registerUser("cancelOwnerBuyer", "13800000221");
        Long otherUserId = registerUser("cancelOtherBuyer", "13800000222");
        Long merchantOwnerId = registerUser("cancelOtherOwner", "13800000223");
        Long merchantId = createApprovedMerchant(merchantOwnerId);
        GroupPackageVO groupPackage = createPackage(merchantId, merchantOwnerId, "他人订单不可取消套餐");
        GroupPackageOrderVO order = groupPackageService.createOrder(groupPackage.getId(), userId);

        assertThrows(RuntimeException.class, () -> groupPackageService.cancelOrder(order.getId(), otherUserId));
        assertEquals(0, groupPackageOrderMapper.selectById(order.getId()).getStatus());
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
        category.setName("美食" + UUID.randomUUID());
        category.setSortOrder(1);
        categoryMapper.insert(category);

        MerchantCreateDTO dto = new MerchantCreateDTO();
        dto.setName("钱包套餐测试店");
        dto.setCategoryId(category.getId());
        dto.setAddress("测试地址");
        dto.setPhone("010-33334444");
        dto.setCoverImage("test.jpg");
        dto.setLatitude(new BigDecimal("39.904200"));
        dto.setLongitude(new BigDecimal("116.407400"));
        Long merchantId = merchantService.create(dto, ownerId).getId();
        Merchant merchant = merchantMapper.selectById(merchantId);
        merchant.setStatus(1);
        merchantMapper.updateById(merchant);
        return merchantId;
    }

    private Long createClaimedCoupon(Long userId, Long merchantId) {
        return createClaimedCoupon(userId, merchantId, 0, "满100减20", "20.00");
    }

    private Long createClaimedCoupon(Long userId, Long merchantId, Integer couponType, String title, String amount) {
        Coupon coupon = new Coupon();
        coupon.setMerchantId(merchantId);
        coupon.setTitle(title);
        coupon.setType(1);
        coupon.setCouponType(couponType);
        coupon.setDiscountValue(new BigDecimal(amount));
        coupon.setThreshold(new BigDecimal("100.00"));
        coupon.setStartTime(LocalDateTime.now().minusDays(1));
        coupon.setEndTime(LocalDateTime.now().plusDays(30));
        coupon.setStatus(1);
        coupon.setDescription("套餐可用");
        couponMapper.insert(coupon);

        UserCoupon userCoupon = new UserCoupon();
        userCoupon.setUserId(userId);
        userCoupon.setCouponId(coupon.getId());
        userCoupon.setStatus(0);
        userCoupon.setCode(UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        userCouponMapper.insert(userCoupon);
        return userCoupon.getId();
    }

    private GroupPackageVO createPackage(Long merchantId, Long merchantOwnerId, String title) {
        GroupPackageCreateDTO createDTO = new GroupPackageCreateDTO();
        createDTO.setMerchantId(merchantId);
        createDTO.setTitle(title);
        createDTO.setContent("套餐内容");
        createDTO.setOriginalPrice(new BigDecimal("168.00"));
        createDTO.setSalePrice(new BigDecimal("128.00"));
        createDTO.setStock(10);
        createDTO.setStartTime(LocalDateTime.now().minusDays(1));
        createDTO.setEndTime(LocalDateTime.now().plusDays(30));
        return groupPackageService.create(createDTO, merchantOwnerId);
    }
}
