package com.example.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.BusinessException;
import com.example.dto.MerchantCreateDTO;
import com.example.entity.Category;
import com.example.entity.GroupPackage;
import com.example.entity.GroupPackageOrder;
import com.example.entity.Merchant;
import com.example.entity.Review;
import com.example.entity.User;
import com.example.enums.OrderStatus;
import com.example.mapper.CategoryMapper;
import com.example.mapper.GroupPackageMapper;
import com.example.mapper.GroupPackageOrderMapper;
import com.example.mapper.MerchantMapper;
import com.example.mapper.ReviewMapper;
import com.example.mapper.UserMapper;
import com.example.service.domain.MerchantDetailCacheService;
import com.example.service.domain.MerchantDetailCacheService.CacheResult;
import com.example.service.domain.MerchantListCacheService;
import com.example.service.domain.MerchantListCacheService.Query;
import com.example.service.domain.MerchantSyncEventPublisher;
import com.example.service.MerchantService;
import com.example.vo.CategoryVO;
import com.example.vo.GroupPackageOrderVO;
import com.example.vo.MerchantDashboardVO;
import com.example.vo.MerchantDashboardVO.TopPackageVO;
import com.example.vo.MerchantVO;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.GeoResult;
import org.springframework.data.geo.GeoResults;
import org.springframework.data.geo.Metrics;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.domain.geo.GeoReference;
import org.springframework.validation.annotation.Validated;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 商家服务实现
 */
@Service
@Validated
public class MerchantServiceImpl implements MerchantService {
    private static final String MERCHANT_GEO_KEY = "geo:merchant";

    @Autowired
    private MerchantMapper merchantMapper;

    @Autowired
    private CategoryMapper categoryMapper;

    @Autowired
    private ReviewMapper reviewMapper;

    @Autowired
    private GroupPackageMapper groupPackageMapper;

    @Autowired
    private GroupPackageOrderMapper groupPackageOrderMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired(required = false)
    private StringRedisTemplate stringRedisTemplate;

    @Autowired(required = false)
    private MerchantDetailCacheService merchantDetailCacheService;

    @Autowired(required = false)
    private MerchantListCacheService merchantListCacheService;

    @Autowired(required = false)
    private MerchantSyncEventPublisher merchantSyncEventPublisher;

    @PostConstruct
    public void initMerchantGeoIndex() {
        if (stringRedisTemplate == null) {
            return;
        }
        // 启动时把已有有效商户预热进 GEO，避免“附近商户”第一次查询直接打爆数据库。
        List<Merchant> merchants = merchantMapper.selectList(new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getStatus, 1)
                .isNotNull(Merchant::getLatitude)
                .isNotNull(Merchant::getLongitude));
        merchants.forEach(this::syncMerchantGeo);
    }

    @Override
    public MerchantVO create(MerchantCreateDTO dto, Long userId) {
        requireLocation(dto);
        Merchant merchant = new Merchant();
        merchant.setName(dto.getName());
        merchant.setCategoryId(dto.getCategoryId());
        merchant.setAddress(dto.getAddress());
        merchant.setPhone(dto.getPhone());
        merchant.setOpeningTime(dto.getOpeningTime());
        merchant.setClosingTime(dto.getClosingTime());
        merchant.setDescription(dto.getDescription());
        merchant.setCoverImage(dto.getCoverImage());
        merchant.setLatitude(dto.getLatitude());
        merchant.setLongitude(dto.getLongitude());
        merchant.setUserId(userId);
        merchant.setStatus(0);

        merchantMapper.insert(merchant);
        syncMerchantGeo(merchant);
        evictMerchantCaches(merchant.getId());
        publishMerchantSync(merchant.getId());
        return buildMerchantVO(merchant);
    }

    @Override
    public Page<MerchantVO> list(int page, int size, Long categoryId, String keyword, String sortBy) {
        return list(page, size, categoryId, null, sortBy, null, null, new BigDecimal("5"));
    }

    @Override
    public Page<MerchantVO> list(int page, int size, Long categoryId, String keyword, String sortBy,
                                 BigDecimal lat, BigDecimal lng, BigDecimal radiusKm) {
        // 列表接口只负责分类/附近/评分/最新展示；关键词搜索统一走 /api/search/all。
        // 附近排序是位置敏感查询，lat/lng/radiusKm 维度太高，不进入列表页缓存。
        if ("nearby".equals(sortBy) && lat != null && lng != null) {
            return listNearby(page, size, categoryId, lat, lng, normalizeRadius(radiusKm));
        }

        Query cacheQuery = buildListCacheQuery(page, size, categoryId, sortBy);
        Page<MerchantVO> cachedPage = getMerchantListCache(cacheQuery);
        if (cachedPage != null) {
            return cachedPage;
        }

        Page<MerchantVO> result;
        // 评分/热度类排序先拿候选商户，再按补充字段排序。
        if ("rating".equals(sortBy) || "popular".equals(sortBy)) {
            result = listByRating(page, size, categoryId);
            putMerchantListCache(cacheQuery, result);
            return result;
        }

        LambdaQueryWrapper<Merchant> wrapper = new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getStatus, 1);

        if (categoryId != null) {
            wrapper.eq(Merchant::getCategoryId, categoryId);
        }

        wrapper.orderByDesc(Merchant::getCreatedAt);

        Page<Merchant> merchantPage = merchantMapper.selectPage(
                new Page<>(page, size), wrapper);

        // 转换为 VO 列表
        Page<MerchantVO> voPage = new Page<>(page, size, merchantPage.getTotal());
        voPage.setRecords(merchantPage.getRecords().stream()
                .map(this::getOrBuildMerchantVO)
                .collect(Collectors.toList()));
        putMerchantListCache(cacheQuery, voPage);
        return voPage;
    }

    @Override
    public List<MerchantVO> listMine(Long userId) {
        return merchantMapper.selectList(
                        new LambdaQueryWrapper<Merchant>()
                                .eq(Merchant::getUserId, userId)
                                .orderByDesc(Merchant::getCreatedAt))
                .stream()
                .map(this::buildMerchantVO)
                .collect(Collectors.toList());
    }

    @Override
    public MerchantVO getDetail(Long id) {
        if (merchantDetailCacheService != null) {
            // 详情缓存内部处理逻辑过期、异步重建和互斥锁回源，服务层只关心最终命中结果。
            CacheResult cached = merchantDetailCacheService.getOrLoad(id, () -> {
                Merchant merchant = merchantMapper.selectById(id);
                return merchant == null ? null : buildMerchantVO(merchant);
            });
            if (cached.hit()) {
                if (cached.empty()) {
                    throw new BusinessException("商家不存在");
                }
                return cached.merchantVO();
            }
        }

        Merchant merchant = merchantMapper.selectById(id);
        if (merchant == null) {
            if (merchantDetailCacheService != null) {
                merchantDetailCacheService.putEmpty(id);
            }
            throw new BusinessException("商家不存在");
        }
        return getOrBuildMerchantVO(merchant);
    }

    @Override
    public MerchantVO update(Long id, MerchantCreateDTO dto, Long userId) {
        requireLocation(dto);
        Merchant merchant = merchantMapper.selectById(id);
        if (merchant == null) {
            throw new BusinessException("商家不存在");
        }
        // 只能修改自己的商家
        if (!merchant.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权限修改该商家");
        }

        merchant.setName(dto.getName());
        merchant.setCategoryId(dto.getCategoryId());
        merchant.setAddress(dto.getAddress());
        merchant.setPhone(dto.getPhone());
        merchant.setOpeningTime(dto.getOpeningTime());
        merchant.setClosingTime(dto.getClosingTime());
        merchant.setDescription(dto.getDescription());
        if (dto.getCoverImage() != null) {
            merchant.setCoverImage(dto.getCoverImage());
        }
        merchant.setLatitude(dto.getLatitude());
        merchant.setLongitude(dto.getLongitude());

        merchantMapper.updateById(merchant);
        syncMerchantGeo(merchant);
        evictMerchantCaches(merchant.getId());
        publishMerchantSync(merchant.getId());
        return buildMerchantVO(merchant);
    }

    @Override
    public MerchantDashboardVO getDashboard(Long merchantId, Long userId) {
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null || !merchant.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权查看该商家经营数据");
        }

        List<GroupPackageOrder> todayOrders = listTodayOrders(merchantId);
        List<GroupPackage> packages = groupPackageMapper.selectList(new LambdaQueryWrapper<GroupPackage>()
                .eq(GroupPackage::getMerchantId, merchantId));
        List<Review> latestReviews = reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                .eq(Review::getMerchantId, merchantId)
                .orderByDesc(Review::getCreatedAt)
                .last("LIMIT 3"));
        List<GroupPackageOrder> recentOrders = groupPackageOrderMapper.selectList(new LambdaQueryWrapper<GroupPackageOrder>()
                .eq(GroupPackageOrder::getMerchantId, merchantId)
                .orderByDesc(GroupPackageOrder::getCreatedAt)
                .orderByDesc(GroupPackageOrder::getId)
                .last("LIMIT 5"));

        return MerchantDashboardVO.builder()
                .merchantId(merchantId)
                .merchantName(merchant.getName())
                .todayOrderCount(todayOrders.size())
                .pendingVerifyCount(countOrdersByStatus(merchantId, OrderStatus.PAID.getCode()))
                .todayIncome(sumPaidIncome(todayOrders))
                .packageCount(packages.size())
                .activePackageCount((int) packages.stream().filter(item -> item.getStatus() != null && item.getStatus() == 1).count())
                .totalSoldCount(packages.stream().mapToInt(item -> item.getSoldCount() == null ? 0 : item.getSoldCount()).sum())
                .avgRating(computeAvgRating(merchantId))
                .reviewCount(computeReviewCount(merchantId))
                .topPackages(buildTopPackages(packages))
                .recentOrders(buildDashboardOrders(recentOrders, merchant))
                .latestReviews(buildLatestReviews(latestReviews))
                .build();
    }

    @Override
    public List<CategoryVO> getAllCategories() {
        return categoryMapper.selectList(
                        new LambdaQueryWrapper<Category>().orderByAsc(Category::getSortOrder))
                .stream()
                .map(c -> CategoryVO.builder()
                        .id(c.getId())
                        .name(c.getName())
                        .icon(c.getIcon())
                        .build())
                .collect(Collectors.toList());
    }

    // ========== 内部方法 ==========

    private Page<MerchantVO> listNearby(int page, int size, Long categoryId,
                                        BigDecimal lat, BigDecimal lng, BigDecimal radiusKm) {
        // 附近列表分两层：Redis GEO 只负责找“附近有哪些商户 ID”，MerchantVO 仍复用详情缓存。
        List<NearbyMerchant> nearby = findNearbyFromRedis(lat, lng, radiusKm);
        // GEO 只给出候选商户，真正的分类过滤还要再走一层。
        nearby = mergeNearby(nearby, findNearbyFromDatabase(categoryId, lat, lng, radiusKm, true));

        List<MerchantVO> filtered = buildNearbyRecords(nearby, categoryId, radiusKm);
        if (filtered.isEmpty()) {
            // Redis 没结果时走数据库兜底，避免附近查询因为索引缺失直接空掉。
            nearby = findNearbyFromDatabase(categoryId, lat, lng, radiusKm, false);
            filtered = buildNearbyRecords(nearby, categoryId, null);
        }
        if (filtered.isEmpty()) {
            return list(page, size, categoryId, null, "latest");
        }

        return toPage(page, size, filtered);
    }

    private List<NearbyMerchant> mergeNearby(List<NearbyMerchant> first, List<NearbyMerchant> second) {
        Map<Long, Double> distanceMap = new java.util.HashMap<>();
        first.forEach(item -> distanceMap.merge(item.merchantId(), item.distanceKm(), Math::min));
        second.forEach(item -> distanceMap.merge(item.merchantId(), item.distanceKm(), Math::min));
        return distanceMap.entrySet().stream()
                .map(entry -> new NearbyMerchant(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing(NearbyMerchant::distanceKm))
                .collect(Collectors.toList());
    }

    private List<MerchantVO> buildNearbyRecords(List<NearbyMerchant> nearby, Long categoryId,
                                                BigDecimal maxDistanceKm) {
        Map<Long, Double> distanceMap = nearby.stream()
                .collect(Collectors.toMap(NearbyMerchant::merchantId, NearbyMerchant::distanceKm, (a, b) -> a));
        Set<Long> ids = nearby.stream().map(NearbyMerchant::merchantId).collect(Collectors.toSet());
        List<Merchant> merchants = ids.isEmpty() ? List.of() : merchantMapper.selectList(new LambdaQueryWrapper<Merchant>()
                .in(Merchant::getId, ids)
                .eq(Merchant::getStatus, 1));

        return merchants.stream()
                .filter(merchant -> categoryId == null || Objects.equals(merchant.getCategoryId(), categoryId))
                // 列表卡片直接复用详情 VO，保证评分、评价数、营业时间口径一致。
                .map(merchant -> withDistance(getOrBuildMerchantVO(merchant), distanceMap.get(merchant.getId())))
                .filter(vo -> vo.getDistanceKm() != null
                        && (maxDistanceKm == null || BigDecimal.valueOf(vo.getDistanceKm()).compareTo(maxDistanceKm) <= 0))
                .sorted(Comparator.comparing(MerchantVO::getDistanceKm))
                .collect(Collectors.toList());
    }

    private List<NearbyMerchant> findNearbyFromRedis(BigDecimal lat, BigDecimal lng, BigDecimal radiusKm) {
        if (stringRedisTemplate == null) return List.of();
        try {
            GeoResults<RedisGeoCommands.GeoLocation<String>> results = stringRedisTemplate.opsForGeo()
                    .search(MERCHANT_GEO_KEY,
                            GeoReference.fromCoordinate(lng.doubleValue(), lat.doubleValue()),
                            new Distance(radiusKm.doubleValue(), Metrics.KILOMETERS),
                            RedisGeoCommands.GeoSearchCommandArgs.newGeoSearchArgs().includeDistance().sortAscending().limit(200));
            if (results == null) return List.of();

            List<NearbyMerchant> nearby = new ArrayList<>();
            for (GeoResult<RedisGeoCommands.GeoLocation<String>> result : results) {
                String member = result.getContent().getName();
                if (member == null) continue;
                try {
                    nearby.add(new NearbyMerchant(Long.parseLong(member), roundDistance(result.getDistance().getValue())));
                } catch (NumberFormatException ignored) {
                    // 忽略非商家 ID 成员。
                }
            }
            return nearby;
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    private List<NearbyMerchant> findNearbyFromDatabase(Long categoryId,
                                                        BigDecimal lat, BigDecimal lng, BigDecimal radiusKm,
                                                        boolean withinRadiusOnly) {
        LambdaQueryWrapper<Merchant> wrapper = new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getStatus, 1)
                .isNotNull(Merchant::getLatitude)
                .isNotNull(Merchant::getLongitude);
        if (categoryId != null) wrapper.eq(Merchant::getCategoryId, categoryId);

        return merchantMapper.selectList(wrapper).stream()
                .map(merchant -> new NearbyMerchant(merchant.getId(), distanceKm(lat, lng, merchant.getLatitude(), merchant.getLongitude())))
                .filter(item -> !withinRadiusOnly || BigDecimal.valueOf(item.distanceKm()).compareTo(radiusKm) <= 0)
                .sorted(Comparator.comparing(NearbyMerchant::distanceKm))
                .collect(Collectors.toList());
    }

    private Page<MerchantVO> listByRating(int page, int size, Long categoryId) {
        LambdaQueryWrapper<Merchant> wrapper = new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getStatus, 1);
        if (categoryId != null) wrapper.eq(Merchant::getCategoryId, categoryId);

        List<MerchantVO> records = merchantMapper.selectList(wrapper).stream()
                .map(this::getOrBuildMerchantVO)
                .sorted(Comparator
                        .comparing(MerchantVO::getAvgRating, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(MerchantVO::getReviewCount, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(MerchantVO::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());
        return toPage(page, size, records);
    }

    private Page<MerchantVO> toPage(int page, int size, List<MerchantVO> records) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.max(size, 1);
        int from = Math.min((safePage - 1) * safeSize, records.size());
        int to = Math.min(from + safeSize, records.size());
        Page<MerchantVO> result = new Page<>(safePage, safeSize, records.size());
        result.setRecords(records.subList(from, to));
        return result;
    }

    private MerchantVO buildMerchantVO(Merchant merchant) {
        return buildMerchantVO(merchant, null);
    }

    private MerchantVO buildMerchantVO(Merchant merchant, Double distanceKm) {
        String categoryName = null;
        if (merchant.getCategoryId() != null) {
            Category category = categoryMapper.selectById(merchant.getCategoryId());
            if (category != null) {
                categoryName = category.getName();
            }
        }

        return MerchantVO.builder()
                .id(merchant.getId())
                .name(merchant.getName())
                .categoryId(merchant.getCategoryId())
                .categoryName(categoryName)
                .address(merchant.getAddress())
                .phone(merchant.getPhone())
                .openingTime(merchant.getOpeningTime())
                .closingTime(merchant.getClosingTime())
                .description(merchant.getDescription())
                .coverImage(merchant.getCoverImage())
                .avgRating(computeAvgRating(merchant.getId()))
                .reviewCount(computeReviewCount(merchant.getId()))
                .images(merchant.getImages())
                .latitude(merchant.getLatitude())
                .longitude(merchant.getLongitude())
                .status(merchant.getStatus())
                .distanceKm(distanceKm)
                .createdAt(merchant.getCreatedAt())
                .build();
    }

    private MerchantVO getOrBuildMerchantVO(Merchant merchant) {
        // 列表卡片和详情页共用同一份商户 VO 缓存，避免重复查询分类、评分、评价数等补充字段。
        if (merchantDetailCacheService != null && merchant.getId() != null) {
            CacheResult cached = getCacheResult(merchant.getId());
            if (cached.hit() && !cached.empty()) {
                return cached.merchantVO();
            }
        }
        MerchantVO vo = buildMerchantVO(merchant);
        if (merchantDetailCacheService != null) {
            merchantDetailCacheService.put(vo);
        }
        return vo;
    }

    private CacheResult getCacheResult(Long merchantId) {
        CacheResult cached = merchantDetailCacheService.get(merchantId);
        return cached == null ? CacheResult.miss() : cached;
    }

    private MerchantVO withDistance(MerchantVO source, Double distanceKm) {
        if (source == null) {
            return null;
        }
        return MerchantVO.builder()
                .id(source.getId())
                .name(source.getName())
                .categoryId(source.getCategoryId())
                .categoryName(source.getCategoryName())
                .address(source.getAddress())
                .phone(source.getPhone())
                .openingTime(source.getOpeningTime())
                .closingTime(source.getClosingTime())
                .description(source.getDescription())
                .coverImage(source.getCoverImage())
                .avgRating(source.getAvgRating())
                .reviewCount(source.getReviewCount())
                .images(source.getImages())
                .latitude(source.getLatitude())
                .longitude(source.getLongitude())
                .status(source.getStatus())
                .distanceKm(distanceKm)
                .createdAt(source.getCreatedAt())
                .build();
    }

    private Double computeAvgRating(Long merchantId) {
        var reviews = reviewMapper.selectList(
                new LambdaQueryWrapper<com.example.entity.Review>()
                        .eq(com.example.entity.Review::getMerchantId, merchantId));
        if (reviews.isEmpty()) return 0.0;
        double avg = reviews.stream().mapToInt(com.example.entity.Review::getRating).average().orElse(0);
        return Math.round(avg * 10.0) / 10.0;
    }

    private List<GroupPackageOrder> listTodayOrders(Long merchantId) {
        LocalDateTime start = LocalDate.now().atStartOfDay();
        LocalDateTime end = start.plusDays(1);
        return groupPackageOrderMapper.selectList(new LambdaQueryWrapper<GroupPackageOrder>()
                .eq(GroupPackageOrder::getMerchantId, merchantId)
                .ge(GroupPackageOrder::getCreatedAt, start)
                .lt(GroupPackageOrder::getCreatedAt, end));
    }

    private Integer countOrdersByStatus(Long merchantId, Integer status) {
        return Math.toIntExact(groupPackageOrderMapper.selectCount(new LambdaQueryWrapper<GroupPackageOrder>()
                .eq(GroupPackageOrder::getMerchantId, merchantId)
                .eq(GroupPackageOrder::getStatus, status)));
    }

    private BigDecimal sumPaidIncome(List<GroupPackageOrder> orders) {
        return orders.stream()
                .filter(order -> OrderStatus.PAID.is(order.getStatus()) || OrderStatus.USED.is(order.getStatus()))
                .map(order -> order.getPayAmount() == null ? BigDecimal.ZERO : order.getPayAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private List<TopPackageVO> buildTopPackages(List<GroupPackage> packages) {
        return packages.stream()
                .sorted(Comparator
                        .comparing((GroupPackage item) -> item.getSoldCount() == null ? 0 : item.getSoldCount()).reversed()
                        .thenComparing(GroupPackage::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(5)
                .map(item -> TopPackageVO.builder()
                        .id(item.getId())
                        .title(item.getTitle())
                        .salePrice(item.getSalePrice())
                        .soldCount(item.getSoldCount())
                        .stock(item.getStock())
                        .status(item.getStatus())
                        .build())
                .collect(Collectors.toList());
    }

    private List<GroupPackageOrderVO> buildDashboardOrders(List<GroupPackageOrder> orders, Merchant merchant) {
        if (orders.isEmpty()) return List.of();
        Set<Long> packageIds = orders.stream().map(GroupPackageOrder::getPackageId).collect(Collectors.toSet());
        Map<Long, GroupPackage> packageMap = groupPackageMapper.selectBatchIds(packageIds).stream()
                .collect(Collectors.toMap(GroupPackage::getId, item -> item));
        return orders.stream()
                .map(order -> {
                    GroupPackage groupPackage = packageMap.get(order.getPackageId());
                    return GroupPackageOrderVO.builder()
                            .id(order.getId())
                            .packageId(order.getPackageId())
                            .packageTitle(groupPackage == null ? "" : groupPackage.getTitle())
                            .merchantId(order.getMerchantId())
                            .merchantName(merchant.getName())
                            .userCouponId(order.getUserCouponId())
                            .packageAmount(order.getPackageAmount())
                            .discountAmount(order.getDiscountAmount())
                            .payAmount(order.getPayAmount())
                            .status(order.getStatus())
                            .statusText(OrderStatus.textOf(order.getStatus()))
                            .verifyCode(String.valueOf(order.getId()))
                            .createdAt(order.getCreatedAt())
                            .build();
                })
                .collect(Collectors.toList());
    }

    private List<MerchantDashboardVO.ReviewVO> buildLatestReviews(List<Review> reviews) {
        if (reviews.isEmpty()) return List.of();
        Set<Long> userIds = reviews.stream().map(Review::getUserId).collect(Collectors.toSet());
        Map<Long, User> userMap = userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, item -> item));
        return reviews.stream()
                .map(review -> {
                    User user = userMap.get(review.getUserId());
                    return MerchantDashboardVO.ReviewVO.builder()
                            .id(review.getId())
                            .userId(review.getUserId())
                            .userName(user == null ? "用户" : user.getUsername())
                            .rating(review.getRating())
                            .content(review.getContent())
                            .createdAt(review.getCreatedAt())
                            .build();
                })
                .collect(Collectors.toList());
    }

    private Integer computeReviewCount(Long merchantId) {
        return Math.toIntExact(reviewMapper.selectCount(
                new LambdaQueryWrapper<com.example.entity.Review>()
                        .eq(com.example.entity.Review::getMerchantId, merchantId)));
    }

    private void syncMerchantGeo(Merchant merchant) {
        if (stringRedisTemplate == null || merchant.getLongitude() == null || merchant.getLatitude() == null) {
            return;
        }
        try {
            // GEO 只负责地理位置检索，不承担商户主数据存储职责。
            stringRedisTemplate.opsForGeo().add(MERCHANT_GEO_KEY,
                    new Point(merchant.getLongitude().doubleValue(), merchant.getLatitude().doubleValue()),
                    String.valueOf(merchant.getId()));
        } catch (RuntimeException ignored) {
            // Redis 不可用时不影响商家主流程，附近查询会走数据库兜底。
        }
    }

    public void evictMerchantDetailCache(Long merchantId) {
        if (merchantDetailCacheService != null) {
            merchantDetailCacheService.evict(merchantId);
        }
    }

    public void evictMerchantListCache() {
        if (merchantListCacheService != null) {
            merchantListCacheService.evictAll();
        }
    }

    public void evictMerchantListCache(Long categoryId) {
        if (merchantListCacheService != null && categoryId != null) {
            merchantListCacheService.evictCategory(categoryId);
        }
    }

    public void evictMerchantCaches(Long merchantId) {
        // 商户主体、评价和搜索索引任一变化，详情缓存和列表缓存都要一起失效。
        evictMerchantDetailCache(merchantId);
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant != null) {
            evictMerchantListCache(merchant.getCategoryId());
        }
    }

    private Query buildListCacheQuery(int page, int size, Long categoryId, String sortBy) {
        // 只缓存低维度的城市/分类榜单语义；附近查询走 GEO，避免坐标进入 key 后缓存膨胀。
        return new Query(page, size, categoryId, sortBy);
    }

    private Page<MerchantVO> getMerchantListCache(Query query) {
        return merchantListCacheService == null ? null : merchantListCacheService.get(query);
    }

    private void putMerchantListCache(Query query, Page<MerchantVO> page) {
        if (merchantListCacheService != null) {
            merchantListCacheService.put(query, page);
        }
    }

    private void publishMerchantSync(Long merchantId) {
        if (merchantSyncEventPublisher != null) {
            merchantSyncEventPublisher.publishUpsert(merchantId);
        }
    }

    private BigDecimal normalizeRadius(BigDecimal radiusKm) {
        if (radiusKm == null || radiusKm.compareTo(BigDecimal.ZERO) <= 0) {
            return new BigDecimal("5");
        }
        return radiusKm.min(new BigDecimal("50"));
    }

    /** 商家位置是附近排序和地理展示的基础字段。 */
    private void requireLocation(MerchantCreateDTO dto) {
        if (dto.getLatitude() == null || dto.getLongitude() == null) {
            throw new BusinessException("请选择商家位置");
        }
    }

    private double distanceKm(BigDecimal lat1, BigDecimal lng1, BigDecimal lat2, BigDecimal lng2) {
        final double earthRadiusKm = 6371.0088;
        double dLat = Math.toRadians(lat2.doubleValue() - lat1.doubleValue());
        double dLng = Math.toRadians(lng2.doubleValue() - lng1.doubleValue());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1.doubleValue()))
                * Math.cos(Math.toRadians(lat2.doubleValue()))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return roundDistance(earthRadiusKm * c);
    }

    private double roundDistance(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private record NearbyMerchant(Long merchantId, Double distanceKm) {}
}
