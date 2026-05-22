package com.example;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.RedisTokenUtil;
import com.example.dto.MerchantCreateDTO;
import com.example.entity.Merchant;
import com.example.entity.Review;
import com.example.service.domain.MerchantDetailCacheService;
import com.example.service.domain.MerchantDetailCacheService.CacheResult;
import com.example.service.domain.MerchantListCacheService;
import com.example.service.domain.MerchantSyncEventPublisher;
import com.example.mapper.CategoryMapper;
import com.example.mapper.GroupPackageMapper;
import com.example.mapper.GroupPackageOrderMapper;
import com.example.mapper.MerchantMapper;
import com.example.mapper.ReviewMapper;
import com.example.service.MerchantService;
import com.example.vo.CategoryVO;
import com.example.vo.MerchantDashboardVO;
import com.example.vo.MerchantVO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 商家模块——集成测试（H2 + Mock Redis）
 */
@SpringBootTest
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class MerchantServiceTest {

    @Autowired
    private MerchantService merchantService;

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

    @MockBean
    private MerchantDetailCacheService merchantDetailCacheService;

    @MockBean
    private MerchantListCacheService merchantListCacheService;

    @MockBean
    private MerchantSyncEventPublisher merchantSyncEventPublisher;

    @MockBean
    private RedisTokenUtil redisTokenUtil;

    private static Long testMerchantId;

    // ==================== 分类测试 ====================

    @Test
    @Order(1)
    @DisplayName("获取所有分类")
    void testGetCategories() {
        // 先插入几条分类数据
        categoryMapper.insert(buildCategory("美食", 1));
        categoryMapper.insert(buildCategory("酒店", 2));

        List<CategoryVO> categories = merchantService.getAllCategories();

        assertNotNull(categories);
        assertTrue(categories.size() >= 2);
        assertEquals("美食", categories.get(0).getName());
    }

    // ==================== 商家入驻测试 ====================

    @Test
    @Order(2)
    @DisplayName("商家入驻——正常创建")
    void testCreateMerchant() {
        MerchantCreateDTO dto = new MerchantCreateDTO();
        dto.setName("测试餐厅");
        dto.setCategoryId(1L);
        dto.setAddress("北京市朝阳区测试路100号");
        dto.setPhone("010-12345678");
        dto.setOpeningTime(java.time.LocalTime.of(9, 0));
        dto.setClosingTime(java.time.LocalTime.of(22, 0));
        dto.setDescription("这是一家测试餐厅");
        dto.setCoverImage("test.jpg");
        dto.setLatitude(new BigDecimal("39.904200"));
        dto.setLongitude(new BigDecimal("116.407400"));

        MerchantVO vo = merchantService.create(dto, 1L);

        assertNotNull(vo);
        assertNotNull(vo.getId());
        assertEquals("测试餐厅", vo.getName());
        assertEquals(0, vo.getStatus()); // 默认待审核

        verify(merchantSyncEventPublisher).publishUpsert(vo.getId());
        testMerchantId = vo.getId();
    }

    @Test
    @Order(3)
    @DisplayName("商家入驻——创建第二家")
    void testCreateSecondMerchant() {
        MerchantCreateDTO dto = new MerchantCreateDTO();
        dto.setName("测试酒店");
        dto.setCategoryId(2L);
        dto.setAddress("上海市浦东新区测试路200号");
        dto.setPhone("021-87654321");
        dto.setCoverImage("test.jpg");
        dto.setLatitude(new BigDecimal("31.230400"));
        dto.setLongitude(new BigDecimal("121.473700"));

        MerchantVO vo = merchantService.create(dto, 1L);
        assertNotNull(vo.getId());
    }

    // ==================== 商家列表测试 ====================

    @Test
    @Order(4)
    @DisplayName("商家列表——全部查询")
    void testListAll() {
        // 注意：创建的商家 status=0（待审核），列表只查 status=1
        // 所以这里直接验证分页框架工作正常即可
        Page<MerchantVO> page = merchantService.list(1, 10, null, null, "latest");

        assertNotNull(page);
        assertEquals(1, page.getCurrent());
    }

    @Test
    @Order(5)
    @DisplayName("商家列表——keyword 不参与列表筛选")
    void testListIgnoresKeywordFilter() {
        com.example.entity.Category cat = buildCategory("列表关键词忽略分类", 26);
        categoryMapper.insert(cat);
        Merchant first = createApprovedMerchant("分类内火锅店", cat.getId(), "北京市朝阳区一号路", "116.410000", "39.910000");
        Merchant second = createApprovedMerchant("分类内咖啡店", cat.getId(), "北京市朝阳区二号路", "116.420000", "39.920000");
        when(merchantListCacheService.get(any())).thenReturn(null);
        when(merchantDetailCacheService.get(anyLong())).thenReturn(CacheResult.miss());

        Page<MerchantVO> result = merchantService.list(1, 10, cat.getId(), "完全不匹配的关键词", "latest");

        assertEquals(2, result.getRecords().size());
        assertTrue(result.getRecords().stream().anyMatch(item -> first.getId().equals(item.getId())));
        assertTrue(result.getRecords().stream().anyMatch(item -> second.getId().equals(item.getId())));
    }

    @Test
    @Order(5)
    @DisplayName("商家列表——卡片数据会写入商户缓存")
    void testListWritesMerchantCardToCache() {
        com.example.entity.Category cat = buildCategory("列表缓存分类", 24);
        categoryMapper.insert(cat);
        Merchant merchant = createApprovedMerchant("列表缓存店", cat.getId(), "北京市朝阳区缓存路", "116.410000", "39.910000");
        when(merchantListCacheService.get(any())).thenReturn(null);
        when(merchantDetailCacheService.get(merchant.getId())).thenReturn(CacheResult.miss());

        Page<MerchantVO> result = merchantService.list(1, 10, cat.getId(), null, "latest");

        assertEquals(1, result.getRecords().size());
        assertEquals(merchant.getId(), result.getRecords().get(0).getId());
        verify(merchantDetailCacheService).put(argThat(vo -> merchant.getId().equals(vo.getId())));
        verify(merchantListCacheService).put(any(), any());
    }

    @Test
    @Order(5)
    @DisplayName("商家列表——命中列表缓存时不再查询商户详情缓存")
    void testListReadsFromListCache() {
        MerchantVO cachedMerchant = MerchantVO.builder()
                .id(888L)
                .name("列表缓存命中店")
                .categoryId(1L)
                .build();
        Page<MerchantVO> cachedPage = new Page<>(1, 10, 1);
        cachedPage.setRecords(List.of(cachedMerchant));
        when(merchantListCacheService.get(any())).thenReturn(cachedPage);

        Page<MerchantVO> result = merchantService.list(1, 10, 1L, null, "latest");

        assertEquals(1, result.getRecords().size());
        assertEquals("列表缓存命中店", result.getRecords().get(0).getName());
        verify(merchantDetailCacheService, never()).get(888L);
        verify(merchantListCacheService, never()).put(any(), any());
    }

    @Test
    @Order(5)
    @DisplayName("商家列表——商户变更时失效列表缓存")
    void testMerchantChangeEvictsListCache() {
        MerchantCreateDTO dto = new MerchantCreateDTO();
        dto.setName("列表失效店");
        dto.setCategoryId(1L);
        dto.setAddress("北京市朝阳区列表失效路");
        dto.setPhone("010-12345678");
        dto.setCoverImage("test.jpg");
        dto.setLatitude(new BigDecimal("39.904200"));
        dto.setLongitude(new BigDecimal("116.407400"));

        MerchantVO vo = merchantService.create(dto, 1L);

        assertNotNull(vo.getId());
        verify(merchantListCacheService).evictCategory(1L);
    }

    @Test
    @Order(6)
    @DisplayName("附近商家——按距离排序并返回距离")
    void testListNearbyMerchantsSortedByDistance() {
        com.example.entity.Category cat = buildCategory("附近测试分类", 20);
        categoryMapper.insert(cat);

        Merchant near = createApprovedMerchant("近处咖啡", cat.getId(), "北京市东城区近处", "116.407500", "39.904100");
        Merchant far = createApprovedMerchant("远处酒店", cat.getId(), "北京市海淀区远处", "116.430000", "39.920000");
        createApprovedMerchant("半径外商家", cat.getId(), "天津市测试路", "117.200000", "39.120000");

        Page<MerchantVO> result = merchantService.list(1, 10, cat.getId(), null,
                "nearby", new BigDecimal("39.904200"), new BigDecimal("116.407400"), new BigDecimal("5"));

        assertEquals(2, result.getRecords().size());
        assertEquals(near.getId(), result.getRecords().get(0).getId());
        assertEquals(far.getId(), result.getRecords().get(1).getId());
        assertNotNull(result.getRecords().get(0).getDistanceKm());
        assertTrue(result.getRecords().get(0).getDistanceKm() < result.getRecords().get(1).getDistanceKm());
    }

    @Test
    @Order(7)
    @DisplayName("附近商家——半径内无结果时展示最近商家")
    void testNearbyFallsBackToNearestMerchantsWhenRadiusHasNoResult() {
        com.example.entity.Category cat = buildCategory("远距离附近分类", 21);
        categoryMapper.insert(cat);

        Merchant closer = createApprovedMerchant("跨城最近店", cat.getId(), "上海市黄浦区测试路", "121.473700", "31.230400");
        Merchant farther = createApprovedMerchant("跨城较远店", cat.getId(), "广州市天河区测试路", "113.264400", "23.129100");

        Page<MerchantVO> result = merchantService.list(1, 10, cat.getId(), null,
                "nearby", new BigDecimal("39.904200"), new BigDecimal("116.407400"), new BigDecimal("5"));

        assertFalse(result.getRecords().isEmpty());
        assertEquals(closer.getId(), result.getRecords().get(0).getId());
        assertEquals(farther.getId(), result.getRecords().get(1).getId());
        assertNotNull(result.getRecords().get(0).getDistanceKm());
    }

    @Test
    @Order(7)
    @DisplayName("附近商家——距离字段不会污染商户基础缓存")
    void testNearbyDistanceDoesNotPolluteMerchantCache() {
        com.example.entity.Category cat = buildCategory("附近缓存隔离分类", 25);
        categoryMapper.insert(cat);
        Merchant merchant = createApprovedMerchant("附近缓存店", cat.getId(), "北京市东城区缓存路", "116.407500", "39.904100");
        MerchantVO cached = MerchantVO.builder()
                .id(merchant.getId())
                .name("附近缓存店")
                .categoryId(cat.getId())
                .categoryName(cat.getName())
                .address("北京市东城区缓存路")
                .build();
        when(merchantDetailCacheService.get(merchant.getId())).thenReturn(CacheResult.hit(cached));

        Page<MerchantVO> result = merchantService.list(1, 10, cat.getId(), null,
                "nearby", new BigDecimal("39.904200"), new BigDecimal("116.407400"), new BigDecimal("5"));

        assertEquals(1, result.getRecords().size());
        assertNotNull(result.getRecords().get(0).getDistanceKm());
        assertNull(cached.getDistanceKm());
    }

    @Test
    @Order(8)
    @DisplayName("商家入驻——位置为必填")
    void testMerchantLocationIsRequired() {
        com.example.entity.Category cat = buildCategory("无坐标附近分类", 23);
        categoryMapper.insert(cat);

        MerchantCreateDTO dto = new MerchantCreateDTO();
        dto.setName("没有坐标的商家");
        dto.setCategoryId(cat.getId());
        dto.setAddress("北京市朝阳区无坐标路");
        dto.setPhone("010-12345678");
        dto.setCoverImage("test.jpg");

        assertThrows(RuntimeException.class, () -> merchantService.create(dto, 1L));
    }

    @Test
    @Order(9)
    @DisplayName("商家列表——评分最高按平均分和评价数排序")
    void testListByRatingSortsByAverageRatingAndReviewCount() {
        com.example.entity.Category cat = buildCategory("评分排序分类", 22);
        categoryMapper.insert(cat);

        Merchant highFew = createApprovedMerchant("高分少评店", cat.getId(), "北京市朝阳区高分路", "116.410000", "39.910000");
        Merchant highMany = createApprovedMerchant("高分多评店", cat.getId(), "北京市朝阳区多评路", "116.420000", "39.920000");
        Merchant low = createApprovedMerchant("低分店", cat.getId(), "北京市朝阳区低分路", "116.430000", "39.930000");
        createReview(highFew.getId(), 5);
        createReview(highMany.getId(), 5);
        createReview(highMany.getId(), 5);
        createReview(low.getId(), 3);

        Page<MerchantVO> result = merchantService.list(1, 10, cat.getId(), null, "rating");

        assertEquals(highMany.getId(), result.getRecords().get(0).getId());
        assertEquals(highFew.getId(), result.getRecords().get(1).getId());
        assertEquals(low.getId(), result.getRecords().get(2).getId());
    }

    @Test
    @Order(10)
    @DisplayName("我的商家——只返回当前用户创建的商家")
    void testListMineOnlyReturnsCurrentUserMerchants() {
        com.example.entity.Category cat = buildCategory("我的商家测试分类", 10);
        categoryMapper.insert(cat);

        MerchantCreateDTO mine = new MerchantCreateDTO();
        mine.setName("当前用户的店");
        mine.setCategoryId(cat.getId());
        mine.setAddress("深圳市南山区测试路100号");
        mine.setPhone("0755-12345678");
        mine.setCoverImage("mine.jpg");
        mine.setLatitude(new BigDecimal("22.543100"));
        mine.setLongitude(new BigDecimal("114.057900"));
        merchantService.create(mine, 1L);

        MerchantCreateDTO dto = new MerchantCreateDTO();
        dto.setName("其他用户的店");
        dto.setCategoryId(cat.getId());
        dto.setAddress("广州市天河区测试路300号");
        dto.setPhone("020-12345678");
        dto.setCoverImage("other.jpg");
        dto.setLatitude(new BigDecimal("23.129100"));
        dto.setLongitude(new BigDecimal("113.264400"));
        merchantService.create(dto, 2L);

        List<MerchantVO> myMerchants = merchantService.listMine(1L);

        assertFalse(myMerchants.isEmpty());
        assertTrue(myMerchants.stream().allMatch(m -> !"其他用户的店".equals(m.getName())));
        assertTrue(myMerchants.stream().anyMatch(m -> "当前用户的店".equals(m.getName())));
    }

    // ==================== 商家详情测试 ====================

    @Test
    @Order(11)
    @DisplayName("商家详情——正常查询")
    void testGetDetail() {
        when(merchantDetailCacheService.getOrLoad(eq(testMerchantId), any())).thenReturn(CacheResult.miss());
        MerchantVO vo = merchantService.getDetail(testMerchantId);

        assertNotNull(vo);
        assertEquals("测试餐厅", vo.getName());
        assertEquals("美食", vo.getCategoryName());
        verify(merchantDetailCacheService).put(any(MerchantVO.class));
    }

    @Test
    @Order(11)
    @DisplayName("商家详情——命中缓存直接返回")
    void testGetDetailFromCache() {
        MerchantVO cached = MerchantVO.builder().id(testMerchantId).name("缓存餐厅").build();
        when(merchantDetailCacheService.getOrLoad(eq(testMerchantId), any())).thenReturn(CacheResult.hit(cached));

        MerchantVO vo = merchantService.getDetail(testMerchantId);

        assertEquals("缓存餐厅", vo.getName());
        verify(merchantDetailCacheService, never()).put(any());
    }

    @Test
    @Order(11)
    @DisplayName("商家详情——命中空值缓存时不再查询数据库")
    void testGetDetailEmptyCacheSkipsDatabase() {
        Long missingId = 999999L;
        when(merchantDetailCacheService.getOrLoad(eq(missingId), any())).thenReturn(CacheResult.emptyHit());

        assertThrows(RuntimeException.class, () -> merchantService.getDetail(missingId));

        verify(merchantDetailCacheService, never()).putEmpty(missingId);
    }

    // ==================== 修改商家测试 ====================

    @Test
    @Order(12)
    @DisplayName("修改商家信息——正常修改")
    void testUpdateMerchant() {
        doNothing().when(merchantDetailCacheService).evict(testMerchantId);
        MerchantCreateDTO dto = new MerchantCreateDTO();
        dto.setName("测试餐厅（已改名）");
        dto.setCategoryId(1L);
        dto.setAddress("北京市朝阳区测试路100号");
        dto.setPhone("010-99999999");
        dto.setDescription("更新后的简介");
        dto.setCoverImage("updated.jpg");
        dto.setLatitude(new BigDecimal("39.904200"));
        dto.setLongitude(new BigDecimal("116.407400"));

        MerchantVO vo = merchantService.update(testMerchantId, dto, 1L);

        assertEquals("测试餐厅（已改名）", vo.getName());
        assertEquals("010-99999999", vo.getPhone());
        verify(merchantDetailCacheService).evict(testMerchantId);
        verify(merchantSyncEventPublisher).publishUpsert(testMerchantId);
    }

    @Test
    @Order(13)
    @DisplayName("商家经营中心——汇总订单、收入、评价和套餐销量")
    void testMerchantDashboardSummarizesOperations() {
        com.example.entity.Category cat = buildCategory("经营中心分类", 30);
        categoryMapper.insert(cat);
        Merchant merchant = createApprovedMerchant("经营中心门店", cat.getId(), "北京市朝阳区经营路", "116.410000", "39.910000");
        Merchant otherMerchant = createApprovedMerchant("其他经营门店", cat.getId(), "北京市朝阳区其他路", "116.420000", "39.920000");

        com.example.entity.GroupPackage hotPackage = createDashboardPackage(merchant.getId(), "招牌双人餐", 8, 2, "128.00");
        com.example.entity.GroupPackage slowPackage = createDashboardPackage(merchant.getId(), "下午茶套餐", 3, 7, "58.00");
        createDashboardPackage(otherMerchant.getId(), "其他店套餐", 99, 1, "99.00");
        insertDashboardOrder(merchant.getId(), hotPackage.getId(), 1L, 1, "108.00");
        insertDashboardOrder(merchant.getId(), hotPackage.getId(), 2L, 4, "128.00");
        insertDashboardOrder(merchant.getId(), slowPackage.getId(), 3L, 0, "58.00");
        insertDashboardOrder(otherMerchant.getId(), hotPackage.getId(), 4L, 1, "999.00");
        createReview(merchant.getId(), 5);
        createReview(merchant.getId(), 4);
        createReview(otherMerchant.getId(), 1);

        MerchantDashboardVO dashboard = merchantService.getDashboard(merchant.getId(), 1L);

        assertEquals(merchant.getId(), dashboard.getMerchantId());
        assertEquals("经营中心门店", dashboard.getMerchantName());
        assertEquals(3, dashboard.getTodayOrderCount());
        assertEquals(1, dashboard.getPendingVerifyCount());
        assertEquals(0, new BigDecimal("236.00").compareTo(dashboard.getTodayIncome()));
        assertEquals(2, dashboard.getPackageCount());
        assertEquals(2, dashboard.getActivePackageCount());
        assertEquals(11, dashboard.getTotalSoldCount());
        assertEquals(4.5, dashboard.getAvgRating());
        assertEquals(2, dashboard.getReviewCount());
        assertEquals("招牌双人餐", dashboard.getTopPackages().get(0).getTitle());
        assertEquals(8, dashboard.getTopPackages().get(0).getSoldCount());
        assertEquals(3, dashboard.getRecentOrders().size());
        assertEquals(2, dashboard.getLatestReviews().size());
    }

    // ========== 辅助方法 ==========

    private com.example.entity.Category buildCategory(String name, int sortOrder) {
        com.example.entity.Category c = new com.example.entity.Category();
        c.setName(name);
        c.setSortOrder(sortOrder);
        return c;
    }

    private Merchant createApprovedMerchant(String name, Long categoryId, String address, String lng, String lat) {
        Merchant merchant = new Merchant();
        merchant.setName(name);
        merchant.setCategoryId(categoryId);
        merchant.setAddress(address);
        merchant.setPhone("010-12345678");
        merchant.setCoverImage("test.jpg");
        merchant.setLongitude(new BigDecimal(lng));
        merchant.setLatitude(new BigDecimal(lat));
        merchant.setUserId(1L);
        merchant.setStatus(1);
        merchantMapper.insert(merchant);
        return merchant;
    }

    private void createReview(Long merchantId, int rating) {
        Review review = new Review();
        review.setUserId(1L);
        review.setMerchantId(merchantId);
        review.setRating(rating);
        review.setContent("测试评价");
        reviewMapper.insert(review);
    }

    private com.example.entity.GroupPackage createDashboardPackage(Long merchantId, String title,
                                                                   int soldCount, int stock, String salePrice) {
        com.example.entity.GroupPackage groupPackage = new com.example.entity.GroupPackage();
        groupPackage.setMerchantId(merchantId);
        groupPackage.setTitle(title);
        groupPackage.setContent("经营中心套餐内容");
        groupPackage.setOriginalPrice(new BigDecimal("168.00"));
        groupPackage.setSalePrice(new BigDecimal(salePrice));
        groupPackage.setStock(stock);
        groupPackage.setSoldCount(soldCount);
        groupPackage.setStartTime(java.time.LocalDateTime.now().minusDays(1));
        groupPackage.setEndTime(java.time.LocalDateTime.now().plusDays(30));
        groupPackage.setStatus(1);
        groupPackageMapper.insert(groupPackage);
        return groupPackage;
    }

    private void insertDashboardOrder(Long merchantId, Long packageId, Long userId, int status, String payAmount) {
        com.example.entity.GroupPackageOrder order = new com.example.entity.GroupPackageOrder();
        order.setId(com.baomidou.mybatisplus.core.toolkit.IdWorker.getId());
        order.setMerchantId(merchantId);
        order.setPackageId(packageId);
        order.setUserId(userId);
        order.setPackageAmount(new BigDecimal(payAmount));
        order.setDiscountAmount(BigDecimal.ZERO);
        order.setPayAmount(new BigDecimal(payAmount));
        order.setStatus(status);
        groupPackageOrderMapper.insert(order);
    }
}
