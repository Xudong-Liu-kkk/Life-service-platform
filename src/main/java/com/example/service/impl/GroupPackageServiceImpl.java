package com.example.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.example.common.BusinessException;
import com.example.dto.GroupPackageCreateDTO;
import com.example.dto.GroupPackageOrderCreateDTO;
import com.example.dto.GroupPackageOrderPayDTO;
import com.example.dto.GroupPackageOrderTimeoutMessage;
import com.example.entity.*;
import com.example.enums.OrderStatus;
import com.example.mapper.*;
import com.example.service.GroupPackageService;
import com.example.service.domain.CouponDomainService;
import com.example.service.domain.WalletDomainService;
import com.example.vo.CouponVO;
import com.example.vo.GroupPackageOrderVO;
import com.example.vo.GroupPackageVO;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.example.config.RabbitMQConfig.GROUP_PACKAGE_ORDER_DELAY_ROUTING_KEY;
import static com.example.config.RabbitMQConfig.GROUP_PACKAGE_ORDER_EXCHANGE;

@Service
public class GroupPackageServiceImpl implements GroupPackageService {

    @Autowired private GroupPackageMapper groupPackageMapper;
    @Autowired private GroupPackageOrderMapper groupPackageOrderMapper;
    @Autowired private MerchantMapper merchantMapper;
    @Autowired private CouponMapper couponMapper;
    @Autowired private UserCouponMapper userCouponMapper;
    @Autowired private CouponDomainService couponDomainService;
    @Autowired private WalletDomainService walletDomainService;
    @Autowired(required = false) private RabbitTemplate rabbitTemplate;

    @Override
    @Transactional
    public GroupPackageVO create(GroupPackageCreateDTO dto, Long userId) {
        // 团购套餐只能由商家本人创建，先校验商户归属再落库。
        Merchant merchant = merchantMapper.selectById(dto.getMerchantId());
        if (merchant == null || !merchant.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权操作该商家");
        }
        if (dto.getEndTime().isBefore(dto.getStartTime())) {
            throw new BusinessException("结束时间不能早于开始时间");
        }

        GroupPackage groupPackage = new GroupPackage();
        groupPackage.setMerchantId(dto.getMerchantId());
        groupPackage.setTitle(dto.getTitle());
        groupPackage.setContent(dto.getContent());
        groupPackage.setOriginalPrice(dto.getOriginalPrice());
        groupPackage.setSalePrice(dto.getSalePrice());
        groupPackage.setStock(dto.getStock());
        groupPackage.setSoldCount(0);
        groupPackage.setStartTime(dto.getStartTime());
        groupPackage.setEndTime(dto.getEndTime());
        groupPackage.setStatus(1);
        groupPackageMapper.insert(groupPackage);
        return buildPackageVO(groupPackage, merchant);
    }

    @Override
    public GroupPackageVO getPackage(Long packageId) {
        // 详情页只展示上架中的套餐，状态不对就直接拦住。
        GroupPackage groupPackage = groupPackageMapper.selectById(packageId);
        if (groupPackage == null || groupPackage.getStatus() != 1) {
            throw new BusinessException("套餐已下架");
        }
        return buildPackageVO(groupPackage, merchantMapper.selectById(groupPackage.getMerchantId()));
    }

    @Override
    public List<GroupPackageVO> listByMerchant(Long merchantId) {
        // 商户端的套餐列表只看有效期内且上架中的套餐。
        List<GroupPackage> packages = groupPackageMapper.selectList(new LambdaQueryWrapper<GroupPackage>()
                .eq(GroupPackage::getMerchantId, merchantId)
                .eq(GroupPackage::getStatus, 1)
                .gt(GroupPackage::getEndTime, LocalDateTime.now())
                .orderByAsc(GroupPackage::getEndTime));
        Merchant merchant = merchantMapper.selectById(merchantId);
        return packages.stream().map(item -> buildPackageVO(item, merchant)).collect(Collectors.toList());
    }

    @Override
    public List<GroupPackageVO> listManage(Long merchantId, Long userId) {
        // 管理页能看到全部历史套餐，但仍然只允许商户本人进入。
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null || !merchant.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权操作该商家");
        }
        return groupPackageMapper.selectList(new LambdaQueryWrapper<GroupPackage>()
                        .eq(GroupPackage::getMerchantId, merchantId)
                        .orderByDesc(GroupPackage::getCreatedAt))
                .stream().map(item -> buildPackageVO(item, merchant)).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void offline(Long packageId, Long userId) {
        GroupPackage groupPackage = groupPackageMapper.selectById(packageId);
        Merchant merchant = groupPackage == null ? null : merchantMapper.selectById(groupPackage.getMerchantId());
        if (groupPackage == null || merchant == null || !merchant.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权操作该套餐");
        }
        groupPackageMapper.update(null, new LambdaUpdateWrapper<GroupPackage>()
                .eq(GroupPackage::getId, packageId)
                .set(GroupPackage::getStatus, 0));
    }

    @Override
    @Transactional
    public GroupPackageOrderVO createOrder(Long packageId, Long userId) {
        return createOrder(packageId, userId, null);
    }

    @Override
    @Transactional
    public GroupPackageOrderVO createOrder(Long packageId, Long userId, GroupPackageOrderCreateDTO dto) {
        // 下单前先校验套餐状态和有效期，避免过期套餐继续被购买。
        GroupPackage groupPackage = groupPackageMapper.selectById(packageId);
        if (groupPackage == null || groupPackage.getStatus() != 1) {
            throw new BusinessException("套餐已下架");
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(groupPackage.getStartTime())) {
            throw new BusinessException("套餐还未开始");
        }
        if (now.isAfter(groupPackage.getEndTime())) {
            throw new BusinessException("套餐已结束");
        }
        // 先扣库存再创建订单，避免超卖。
        int updatedStock = groupPackageMapper.update(null,
                new LambdaUpdateWrapper<GroupPackage>()
                        .eq(GroupPackage::getId, packageId)
                        .eq(GroupPackage::getStatus, 1)
                        .gt(GroupPackage::getStock, 0)
                        .setSql("stock = stock - 1")
                        .setSql("sold_count = sold_count + 1"));
        if (updatedStock != 1) {
            throw new BusinessException("套餐库存不足");
        }

        // 订单创建时可选用一张优惠券，最终支付金额由优惠券抵扣后计算。
        Long userCouponId = dto == null ? null : dto.getUserCouponId();
        Coupon selectedCoupon = null;
        BigDecimal discountAmount = BigDecimal.ZERO;
        if (userCouponId != null) {
            selectedCoupon = couponDomainService.validateUsableCoupon(userCouponId, userId,
                    groupPackage.getMerchantId(), groupPackage.getSalePrice());
            discountAmount = selectedCoupon.getDiscountValue().min(groupPackage.getSalePrice());
        }
        BigDecimal payAmount = groupPackage.getSalePrice().subtract(discountAmount).max(BigDecimal.ZERO);

        // 订单先落 PENDING，再交给延时消息处理超时取消。
        GroupPackageOrder order = new GroupPackageOrder();
        order.setId(IdWorker.getId());
        order.setPackageId(packageId);
        order.setMerchantId(groupPackage.getMerchantId());
        order.setUserId(userId);
        order.setUserCouponId(userCouponId);
        order.setPackageAmount(groupPackage.getSalePrice());
        order.setDiscountAmount(discountAmount);
        order.setPayAmount(payAmount);
        order.setStatus(OrderStatus.PENDING.getCode());
        groupPackageOrderMapper.insert(order);
        sendOrderTimeoutMessage(order.getId());
        return buildOrderVO(order, groupPackage, merchantMapper.selectById(groupPackage.getMerchantId()), selectedCoupon);
    }

    @Override
    public GroupPackageOrderVO getOrder(Long orderId, Long userId) {
        GroupPackageOrder order = loadUserOrder(orderId, userId);
        GroupPackage groupPackage = groupPackageMapper.selectById(order.getPackageId());
        Merchant merchant = merchantMapper.selectById(order.getMerchantId());
        Coupon coupon = loadOrderCoupon(order);
        return buildOrderVO(order, groupPackage, merchant, coupon);
    }

    @Override
    public List<GroupPackageOrderVO> listOrders(Long userId) {
        List<GroupPackageOrder> orders = groupPackageOrderMapper.selectList(new LambdaQueryWrapper<GroupPackageOrder>()
                .eq(GroupPackageOrder::getUserId, userId)
                .orderByDesc(GroupPackageOrder::getCreatedAt)
                .orderByDesc(GroupPackageOrder::getId));
        if (orders.isEmpty()) return List.of();

        Set<Long> packageIds = orders.stream().map(GroupPackageOrder::getPackageId).collect(Collectors.toSet());
        Set<Long> merchantIds = orders.stream().map(GroupPackageOrder::getMerchantId).collect(Collectors.toSet());
        Map<Long, GroupPackage> packageMap = groupPackageMapper.selectBatchIds(packageIds).stream()
                .collect(Collectors.toMap(GroupPackage::getId, item -> item));
        Map<Long, Merchant> merchantMap = merchantMapper.selectBatchIds(merchantIds).stream()
                .collect(Collectors.toMap(Merchant::getId, item -> item));

        return orders.stream()
                .map(order -> buildOrderVO(order, packageMap.get(order.getPackageId()), merchantMap.get(order.getMerchantId()), loadOrderCoupon(order)))
                .collect(Collectors.toList());
    }

    @Override
    public List<GroupPackageOrderVO> listMerchantOrders(Long merchantId, Long userId) {
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null || !merchant.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权查看该商家订单");
        }

        List<GroupPackageOrder> orders = groupPackageOrderMapper.selectList(new LambdaQueryWrapper<GroupPackageOrder>()
                .eq(GroupPackageOrder::getMerchantId, merchantId)
                .orderByDesc(GroupPackageOrder::getCreatedAt)
                .orderByDesc(GroupPackageOrder::getId));
        if (orders.isEmpty()) return List.of();

        Set<Long> packageIds = orders.stream().map(GroupPackageOrder::getPackageId).collect(Collectors.toSet());
        Map<Long, GroupPackage> packageMap = groupPackageMapper.selectBatchIds(packageIds).stream()
                .collect(Collectors.toMap(GroupPackage::getId, item -> item));

        return orders.stream()
                .map(order -> buildOrderVO(order, packageMap.get(order.getPackageId()), merchant, loadOrderCoupon(order)))
                .collect(Collectors.toList());
    }

    @Override
    public List<CouponVO> listUsableCoupons(Long orderId, Long userId) {
        GroupPackageOrder order = loadUserOrder(orderId, userId);
        return couponDomainService.findUsableCoupons(userId, order.getMerchantId(), order.getPackageAmount()).stream()
                .map(this::buildUserCouponVO)
                .collect(Collectors.toList());
    }

    @Override
    public List<CouponVO> listUsableCouponsByPackage(Long packageId, Long userId) {
        GroupPackage groupPackage = groupPackageMapper.selectById(packageId);
        if (groupPackage == null || groupPackage.getStatus() != 1) {
            throw new BusinessException("套餐已下架");
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(groupPackage.getStartTime())) {
            throw new BusinessException("套餐还未开始");
        }
        if (now.isAfter(groupPackage.getEndTime())) {
            throw new BusinessException("套餐已结束");
        }
        return couponDomainService.findUsableCoupons(userId, groupPackage.getMerchantId(), groupPackage.getSalePrice()).stream()
                .map(this::buildUserCouponVO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public GroupPackageOrderVO payOrder(Long orderId, Long userId, GroupPackageOrderPayDTO dto) {
        // 已支付订单直接返回当前详情，避免重复扣款。
        GroupPackageOrder order = loadUserOrder(orderId, userId);
        if (OrderStatus.PAID.is(order.getStatus())) {
            return getOrder(orderId, userId);
        }
        if (!OrderStatus.PENDING.is(order.getStatus())) {
            throw new BusinessException("订单状态不可支付");
        }

        Coupon selectedCoupon = null;
        BigDecimal discountAmount = order.getDiscountAmount() == null ? BigDecimal.ZERO : order.getDiscountAmount();
        BigDecimal payAmount = order.getPayAmount() == null ? order.getPackageAmount() : order.getPayAmount();
        Long userCouponId = order.getUserCouponId();
        if (userCouponId == null && dto != null) {
            userCouponId = dto.getUserCouponId();
        }
        if (userCouponId != null && order.getUserCouponId() == null) {
            selectedCoupon = couponDomainService.validateUsableCoupon(userCouponId, userId,
                    order.getMerchantId(), order.getPackageAmount());
            discountAmount = selectedCoupon.getDiscountValue().min(order.getPackageAmount());
            payAmount = order.getPackageAmount().subtract(discountAmount).max(BigDecimal.ZERO);
        } else if (userCouponId != null) {
            selectedCoupon = couponDomainService.validateUsableCoupon(userCouponId, userId,
                    order.getMerchantId(), order.getPackageAmount());
        }

        // 订单状态必须先从 PENDING 变成 PAID，再去扣钱包和核销优惠券。
        int orderUpdated = groupPackageOrderMapper.update(null, new LambdaUpdateWrapper<GroupPackageOrder>()
                .eq(GroupPackageOrder::getId, orderId)
                .eq(GroupPackageOrder::getUserId, userId)
                .eq(GroupPackageOrder::getStatus, OrderStatus.PENDING.getCode())
                .set(GroupPackageOrder::getUserCouponId, userCouponId)
                .set(GroupPackageOrder::getDiscountAmount, discountAmount)
                .set(GroupPackageOrder::getPayAmount, payAmount)
                .set(GroupPackageOrder::getStatus, OrderStatus.PAID.getCode()));
        if (orderUpdated != 1) {
            throw new BusinessException("订单状态变动，请重试");
        }

        walletDomainService.debit(userId, orderId, payAmount, "团购套餐支付");
        if (userCouponId != null) {
            couponDomainService.consumeCoupon(userCouponId, userId);
        }
        return getOrder(orderId, userId);
    }

    @Override
    @Transactional
    public GroupPackageOrderVO cancelOrder(Long orderId, Long userId) {
        // 取消逻辑分两类：未支付取消只回库存，已支付取消要走退款链路。
        GroupPackageOrder order = loadUserOrder(orderId, userId);
        if (OrderStatus.CANCELLED.is(order.getStatus()) || OrderStatus.REFUNDED.is(order.getStatus())) {
            return getOrder(orderId, userId);
        }
        if (OrderStatus.PENDING.is(order.getStatus())) {
            int updated = groupPackageOrderMapper.update(null, new LambdaUpdateWrapper<GroupPackageOrder>()
                    .eq(GroupPackageOrder::getId, orderId)
                    .eq(GroupPackageOrder::getUserId, userId)
                    .eq(GroupPackageOrder::getStatus, OrderStatus.PENDING.getCode())
                    .set(GroupPackageOrder::getStatus, OrderStatus.CANCELLED.getCode()));
            if (updated != 1) {
                throw new BusinessException("订单状态变动，请重试");
            }
            restorePackageStock(order.getPackageId());
            return getOrder(orderId, userId);
        }
        if (OrderStatus.PAID.is(order.getStatus())) {
            refundPaidOrder(order);
            return getOrder(orderId, userId);
        }
        throw new BusinessException("订单状态不可取消");
    }

    @Override
    @Transactional
    public GroupPackageOrderVO verifyOrder(Long orderId, Long userId) {
        // 核销只允许商家本人操作，而且只能核销已支付订单。
        GroupPackageOrder order = groupPackageOrderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException("订单不存在");
        }
        Merchant merchant = merchantMapper.selectById(order.getMerchantId());
        if (merchant == null || !merchant.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权核销该订单");
        }
        if (OrderStatus.USED.is(order.getStatus())) {
            return buildOrderVO(order, groupPackageMapper.selectById(order.getPackageId()), merchant, loadOrderCoupon(order));
        }
        if (!OrderStatus.PAID.is(order.getStatus())) {
            throw new BusinessException("只有已支付订单可以核销");
        }

        int updated = groupPackageOrderMapper.update(null, new LambdaUpdateWrapper<GroupPackageOrder>()
                .eq(GroupPackageOrder::getId, orderId)
                .eq(GroupPackageOrder::getMerchantId, merchant.getId())
                .eq(GroupPackageOrder::getStatus, OrderStatus.PAID.getCode())
                .set(GroupPackageOrder::getStatus, OrderStatus.USED.getCode()));
        if (updated != 1) {
            throw new BusinessException("订单状态变动，请重试");
        }
        GroupPackageOrder verified = groupPackageOrderMapper.selectById(orderId);
        return buildOrderVO(verified, groupPackageMapper.selectById(verified.getPackageId()), merchant, loadOrderCoupon(verified));
    }

    @Override
    @Transactional
    public GroupPackageOrderVO verifyOrderByCode(String verifyCode, Long userId) {
        Long orderId = parseVerifyCode(verifyCode);
        return verifyOrder(orderId, userId);
    }

    @Override
    @Transactional
    public void cancelExpiredOrder(Long orderId) {
        GroupPackageOrder order = groupPackageOrderMapper.selectById(orderId);
        if (order == null || !OrderStatus.PENDING.is(order.getStatus())) {
            return;
        }

        int updated = groupPackageOrderMapper.update(null, new LambdaUpdateWrapper<GroupPackageOrder>()
                .eq(GroupPackageOrder::getId, orderId)
                .eq(GroupPackageOrder::getStatus, OrderStatus.PENDING.getCode())
                .set(GroupPackageOrder::getStatus, OrderStatus.CANCELLED.getCode()));
        if (updated == 1) {
            restorePackageStock(order.getPackageId());
        }
    }

    private GroupPackageOrder loadUserOrder(Long orderId, Long userId) {
        // 用户订单统一从这里加载，避免“查到但不是自己的订单”这种越权问题散落各处。
        GroupPackageOrder order = groupPackageOrderMapper.selectById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BusinessException("订单不存在");
        }
        return order;
    }

    private void sendOrderTimeoutMessage(Long orderId) {
        if (rabbitTemplate == null) return;
        // 订单超时取消交给延时消息，不阻塞创建主流程。
        rabbitTemplate.convertAndSend(GROUP_PACKAGE_ORDER_EXCHANGE, GROUP_PACKAGE_ORDER_DELAY_ROUTING_KEY,
                new GroupPackageOrderTimeoutMessage(orderId));
    }

    private void refundPaidOrder(GroupPackageOrder order) {
        // 已支付订单取消时，必须同步处理优惠券回滚、库存回滚和钱包退款。
        int orderUpdated = groupPackageOrderMapper.update(null, new LambdaUpdateWrapper<GroupPackageOrder>()
                .eq(GroupPackageOrder::getId, order.getId())
                .eq(GroupPackageOrder::getUserId, order.getUserId())
                .eq(GroupPackageOrder::getStatus, OrderStatus.PAID.getCode())
                .set(GroupPackageOrder::getStatus, OrderStatus.REFUNDED.getCode()));
        if (orderUpdated != 1) {
            throw new BusinessException("订单状态变动，请重试");
        }

        couponDomainService.restoreCoupon(order.getUserCouponId(), order.getUserId());
        restorePackageStock(order.getPackageId());
        walletDomainService.refund(order.getUserId(), order.getId(), order.getPayAmount(), "团购套餐退款");
    }

    private void restorePackageStock(Long packageId) {
        groupPackageMapper.update(null, new LambdaUpdateWrapper<GroupPackage>()
                .eq(GroupPackage::getId, packageId)
                .setSql("stock = stock + 1")
                .setSql("sold_count = CASE WHEN sold_count > 0 THEN sold_count - 1 ELSE 0 END"));
    }

    private Coupon loadOrderCoupon(GroupPackageOrder order) {
        if (order.getUserCouponId() == null) return null;
        UserCoupon userCoupon = userCouponMapper.selectById(order.getUserCouponId());
        return userCoupon == null ? null : couponMapper.selectById(userCoupon.getCouponId());
    }

    private Long parseVerifyCode(String verifyCode) {
        if (verifyCode == null || verifyCode.trim().isEmpty()) {
            throw new BusinessException("请输入核销码");
        }
        try {
            return Long.valueOf(verifyCode.trim());
        } catch (NumberFormatException ex) {
            throw new BusinessException("核销码格式不正确");
        }
    }

    private CouponVO buildUserCouponVO(UserCoupon userCoupon) {
        Coupon coupon = couponMapper.selectById(userCoupon.getCouponId());
        Merchant merchant = coupon == null ? null : merchantMapper.selectById(coupon.getMerchantId());
        return CouponVO.builder()
                .id(coupon.getId())
                .merchantId(coupon.getMerchantId())
                .merchantName(merchant == null ? "" : merchant.getName())
                .title(coupon.getTitle())
                .type(coupon.getType())
                .couponType(coupon.getCouponType())
                .discountValue(coupon.getDiscountValue())
                .threshold(coupon.getThreshold())
                .startTime(coupon.getStartTime())
                .endTime(coupon.getEndTime())
                .status(coupon.getStatus())
                .description(coupon.getDescription())
                .claimed(true)
                .userCouponId(userCoupon.getId())
                .userCouponStatus(userCoupon.getStatus())
                .usedAt(userCoupon.getUsedAt())
                .build();
    }

    private GroupPackageVO buildPackageVO(GroupPackage item, Merchant merchant) {
        return GroupPackageVO.builder()
                .id(item.getId())
                .merchantId(item.getMerchantId())
                .merchantName(merchant == null ? "" : merchant.getName())
                .title(item.getTitle())
                .content(item.getContent())
                .originalPrice(item.getOriginalPrice())
                .salePrice(item.getSalePrice())
                .stock(item.getStock())
                .soldCount(item.getSoldCount())
                .startTime(item.getStartTime())
                .endTime(item.getEndTime())
                .status(item.getStatus())
                .createdAt(item.getCreatedAt())
                .build();
    }

    private GroupPackageOrderVO buildOrderVO(GroupPackageOrder order, GroupPackage groupPackage, Merchant merchant, Coupon coupon) {
        return GroupPackageOrderVO.builder()
                .id(order.getId())
                .packageId(order.getPackageId())
                .packageTitle(groupPackage == null ? "" : groupPackage.getTitle())
                .merchantId(order.getMerchantId())
                .merchantName(merchant == null ? "" : merchant.getName())
                .userCouponId(order.getUserCouponId())
                .couponTitle(coupon == null ? null : coupon.getTitle())
                .packageAmount(order.getPackageAmount())
                .discountAmount(order.getDiscountAmount())
                .payAmount(order.getPayAmount())
                .status(order.getStatus())
                .statusText(OrderStatus.textOf(order.getStatus()))
                // 当前使用订单号作为核销码，后续若要随机码可只替换这里和查询逻辑。
                .verifyCode(String.valueOf(order.getId()))
                .createdAt(order.getCreatedAt())
                .build();
    }
}
