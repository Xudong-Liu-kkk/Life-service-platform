package com.example;

import com.example.entity.Category;
import com.example.entity.Merchant;
import com.example.entity.Post;
import com.example.entity.Review;
import com.example.entity.SearchKeyword;
import com.example.entity.User;
import com.example.mapper.CategoryMapper;
import com.example.mapper.MerchantMapper;
import com.example.mapper.PostMapper;
import com.example.mapper.ReviewMapper;
import com.example.mapper.SearchKeywordMapper;
import com.example.mapper.UserMapper;
import com.example.search.MerchantSearchDocument;
import com.example.search.MerchantSearchIndexService;
import com.example.search.MerchantSearchRepository;
import com.example.service.SearchService;
import com.example.service.domain.MerchantSyncEventPublisher;
import com.example.service.impl.SearchServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import org.mockito.ArgumentCaptor;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SearchServiceTest {

    @Autowired private SearchService searchService;
    @Autowired private SearchKeywordMapper searchKeywordMapper;
    @Autowired private CategoryMapper categoryMapper;
    @Autowired private MerchantMapper merchantMapper;
    @Autowired private PostMapper postMapper;
    @Autowired private UserMapper userMapper;
    @Autowired private ReviewMapper reviewMapper;
    @Autowired private SearchServiceImpl searchServiceImpl;
    @Autowired private MerchantSearchIndexService merchantSearchIndexService;

    @MockBean private com.example.common.RedisTokenUtil redisTokenUtil;
    @MockBean private MerchantSearchRepository merchantSearchRepository;
    @MockBean private MerchantSyncEventPublisher merchantSyncEventPublisher;

    @BeforeEach
    void resetSearchMode() {
        ReflectionTestUtils.setField(searchServiceImpl, "elasticsearchEnabled", false);
    }

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () ->
                "jdbc:h2:mem:testdb_search_service;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER");
    }

    @Test
    @DisplayName("搜索建议合并热门词、商家、笔记和用户并去重限量")
    void suggestCombinesKeywordsAndEntities() {
        ReflectionTestUtils.setField(searchServiceImpl, "elasticsearchEnabled", true);
        Long categoryId = createCategory();
        createKeyword("火锅", 20);
        createKeyword("火锅套餐", 8);
        createMerchant(categoryId, "火锅研究所", "市中心火锅街", "cover.jpg");
        createPost("火锅探店攻略", "这家火锅很适合聚餐", 12, 100);
        createUser("火锅达人", "13900000001");
        Map<String, Object> esMerchant = new java.util.HashMap<>();
        esMerchant.put("title", "火锅研究所");
        when(merchantSearchRepository.search(eq("火"), eq(4), eq(null))).thenReturn(List.of(esMerchant));

        List<String> suggestions = searchService.suggest("火", 6);

        assertTrue(suggestions.contains("火锅"));
        assertTrue(suggestions.contains("火锅套餐"));
        assertTrue(suggestions.contains("火锅研究所"));
        assertFalse(suggestions.contains("火锅探店攻略"));
        assertFalse(suggestions.contains("火锅达人"));
        assertTrue(suggestions.size() <= 6);
    }

    @Test
    @DisplayName("统一搜索返回带评分的卡片字段并让标题命中优先")
    @SuppressWarnings("unchecked")
    void searchAllReturnsRankedCardResults() {
        Long categoryId = createCategory();
        createMerchant(categoryId, "火锅研究所", "人民路88号", "merchant.jpg");
        createMerchant(categoryId, "川味小馆", "火锅街12号", "address.jpg");
        createPost("火锅探店攻略", "牛油锅底很香", 30, 300);
        createUser("火锅玩家", "13900000002");

        Map<String, Object> result = searchService.searchAll("火锅", 1, 10);
        List<Map<String, Object>> merchants = (List<Map<String, Object>>) result.get("merchants");
        List<Map<String, Object>> all = (List<Map<String, Object>>) result.get("all");

        assertFalse(all.isEmpty());
        assertTrue(merchants.stream().anyMatch(item -> "火锅研究所".equals(item.get("title"))));
        assertTrue(all.get(0).containsKey("score"));
        assertTrue(all.get(0).containsKey("subtitle"));
        assertTrue(all.get(0).containsKey("cover"));
    }

    @Test
    @DisplayName("商户搜索结果携带平均评分和评价数")
    @SuppressWarnings("unchecked")
    void searchMerchantResultsIncludeReviewStats() {
        Long categoryId = createCategory("搜索评分分类");
        Long merchantId = createMerchant(categoryId, "评分展示火锅", "人民路99号", "rating.jpg");
        createReview(merchantId, 5);
        createReview(merchantId, 4);

        Map<String, Object> result = searchService.searchAll("评分展示", 1, 10);
        List<Map<String, Object>> merchants = (List<Map<String, Object>>) result.get("merchants");

        assertEquals(1, merchants.size());
        assertEquals(4.5, (Double) merchants.get(0).get("avgRating"), 0.001);
        assertEquals(2, merchants.get(0).get("reviewCount"));
    }

    @Test
    @DisplayName("ES 商户搜索结果卡片直接使用索引字段，不再回表补详情")
    @SuppressWarnings("unchecked")
    void elasticsearchMerchantResultsUseIndexFieldsWithoutDatabaseEnrichment() {
        ReflectionTestUtils.setField(searchServiceImpl, "elasticsearchEnabled", true);
        Long categoryId = createCategory("ES营业时间分类");
        Long merchantId = createMerchant(categoryId, "营业时间火锅", "人民路100号", "hours.jpg",
                java.time.LocalTime.of(9, 30), java.time.LocalTime.of(22, 0));
        Map<String, Object> esMerchant = new java.util.HashMap<>();
        esMerchant.put("type", "merchant");
        esMerchant.put("id", merchantId);
        esMerchant.put("title", "营业时间火锅");
        esMerchant.put("name", "营业时间火锅");
        esMerchant.put("address", "ES索引地址");
        esMerchant.put("desc", "ES索引地址");
        esMerchant.put("cover", "es-hours.jpg");
        esMerchant.put("coverImage", "es-hours.jpg");
        esMerchant.put("categoryId", categoryId);
        esMerchant.put("categoryName", "ES营业时间分类");
        esMerchant.put("businessHours", "10:00-23:00");
        esMerchant.put("avgRating", 4.8);
        esMerchant.put("reviewCount", 12);
        esMerchant.put("score", 100);
        when(merchantSearchRepository.search(eq("营业时间"), eq(10), eq(null))).thenReturn(List.of(esMerchant));

        Map<String, Object> result = searchService.searchAll("营业时间", 1, 10);
        List<Map<String, Object>> merchants = (List<Map<String, Object>>) result.get("merchants");

        assertEquals(1, merchants.size());
        assertEquals("10:00-23:00", merchants.get(0).get("businessHours"));
        assertEquals("ES索引地址", merchants.get(0).get("address"));
        assertEquals("es-hours.jpg", merchants.get(0).get("coverImage"));
        assertEquals(4.8, (Double) merchants.get(0).get("avgRating"), 0.001);
        assertEquals(12, merchants.get(0).get("reviewCount"));
    }

    @Test
    @DisplayName("搜索笔记只匹配标题，不匹配正文内容")
    @SuppressWarnings("unchecked")
    void searchPostsOnlyMatchesTitle() {
        createPost("周末探店记录", "正文里提到了隐藏词", 5, 50);
        createPost("隐藏词精选攻略", "标题命中时才应该出现", 6, 60);

        Map<String, Object> result = searchService.searchAll("隐藏词", 1, 10);
        List<Map<String, Object>> posts = (List<Map<String, Object>>) result.get("posts");

        assertEquals(1, posts.size());
        assertEquals("隐藏词精选攻略", posts.get(0).get("title"));
    }

    @Test
    @DisplayName("商户分类菜单只返回当前搜索命中的商户分类")
    @SuppressWarnings("unchecked")
    void searchMerchantCategoriesOnlyIncludesMatchedMerchantCategories() {
        Long hotpotCategoryId = createCategory("动态分类火锅");
        Long cafeCategoryId = createCategory("动态分类咖啡");
        Long hotelCategoryId = createCategory("动态分类酒店");
        createMerchant(hotpotCategoryId, "蓝鲸动态分类火锅", "人民路88号", "hotpot.jpg");
        createMerchant(cafeCategoryId, "蓝鲸动态分类咖啡", "青年路12号", "cafe.jpg");
        createMerchant(hotelCategoryId, "云端酒店", "度假区1号", "hotel.jpg");

        Map<String, Object> result = searchService.searchAll("蓝鲸动态分类", 1, 10);
        List<Map<String, Object>> categories = (List<Map<String, Object>>) result.get("merchantCategories");

        assertEquals(2, categories.size());
        assertTrue(categories.stream().anyMatch(item -> item.get("id").equals(hotpotCategoryId) && item.get("name").equals("动态分类火锅")));
        assertTrue(categories.stream().anyMatch(item -> item.get("id").equals(cafeCategoryId) && item.get("name").equals("动态分类咖啡")));
        assertFalse(categories.stream().anyMatch(item -> item.get("id").equals(hotelCategoryId)));
    }

    @Test
    @DisplayName("分类上下文搜索只限制商户结果，不影响用户和笔记")
    @SuppressWarnings("unchecked")
    void searchWithMerchantCategoryOnlyRestrictsMerchants() {
        Long foodCategoryId = createCategory("限定分类美食");
        Long hotelCategoryId = createCategory("限定分类酒店");
        createMerchant(foodCategoryId, "青橙限定店", "美食街1号", "food.jpg");
        createMerchant(hotelCategoryId, "青橙限定酒店", "酒店路2号", "hotel.jpg");
        createPost("青橙限定笔记", "标题命中", 3, 30);
        createUser("青橙限定用户", "13900000003");

        Map<String, Object> result = searchService.searchAll("青橙限定", 1, 10, foodCategoryId);
        List<Map<String, Object>> merchants = (List<Map<String, Object>>) result.get("merchants");
        List<Map<String, Object>> posts = (List<Map<String, Object>>) result.get("posts");
        List<Map<String, Object>> users = (List<Map<String, Object>>) result.get("users");

        assertEquals(1, merchants.size());
        assertEquals(foodCategoryId, merchants.get(0).get("categoryId"));
        assertEquals(1, posts.size());
        assertEquals(1, users.size());
    }

    @Test
    @DisplayName("商户联想只返回商户名称命中的卡片字段并支持分类限定")
    void merchantSuggestionsOnlyReturnsMatchedMerchantsInCategory() {
        Long foodCategoryId = createCategory("联想分类美食");
        Long hotelCategoryId = createCategory("联想分类酒店");
        createMerchant(foodCategoryId, "青橙联想火锅", "美食街1号", "food.jpg");
        createMerchant(hotelCategoryId, "青橙联想酒店", "酒店路2号", "hotel.jpg");
        createPost("青橙联想笔记", "笔记不应该进入商户联想", 3, 30);
        createUser("青橙联想用户", "13900000004");

        List<Map<String, Object>> suggestions = searchService.merchantSuggestions("青橙联想", 8, foodCategoryId);

        assertEquals(1, suggestions.size());
        Map<String, Object> item = suggestions.get(0);
        assertEquals("merchant", item.get("type"));
        assertEquals("青橙联想火锅", item.get("title"));
        assertEquals(foodCategoryId, item.get("categoryId"));
        assertEquals("联想分类美食", item.get("categoryName"));
        assertEquals("food.jpg", item.get("cover"));
        assertTrue(String.valueOf(item.get("highlightTitle")).contains("<mark>青橙联想</mark>"));
    }

    @Test
    @DisplayName("商户搜索优先使用 ES 返回结果")
    @SuppressWarnings("unchecked")
    void searchAllUsesElasticsearchMerchantResultsWhenAvailable() {
        ReflectionTestUtils.setField(searchServiceImpl, "elasticsearchEnabled", true);
        Long categoryId = createCategory("ES分类美食");
        createMerchant(categoryId, "数据库里的 ES 火锅", "数据库地址", "db.jpg");
        Map<String, Object> esMerchant = new java.util.HashMap<>();
        esMerchant.put("type", "merchant");
        esMerchant.put("id", 9001L);
        esMerchant.put("title", "ES里的火锅店");
        esMerchant.put("subtitle", "商户");
        esMerchant.put("desc", "ES地址");
        esMerchant.put("cover", "es.jpg");
        esMerchant.put("categoryId", categoryId);
        esMerchant.put("categoryName", "ES分类美食");
        esMerchant.put("highlightTitle", "<mark>ES火锅</mark>店");
        esMerchant.put("score", 120);
        when(merchantSearchRepository.search(eq("ES火锅"), eq(10), eq(null))).thenReturn(List.of(esMerchant));

        Map<String, Object> result = searchService.searchAll("ES火锅", 1, 10);
        List<Map<String, Object>> merchants = (List<Map<String, Object>>) result.get("merchants");

        assertEquals(1, merchants.size());
        assertEquals("ES里的火锅店", merchants.get(0).get("title"));
        assertEquals("<mark>ES火锅</mark>店", merchants.get(0).get("highlightTitle"));
    }

    @Test
    @DisplayName("ES 启用且返回空商户结果时不再用 SQL 模糊查询补商户")
    @SuppressWarnings("unchecked")
    void searchAllDoesNotFallbackToSqlWhenElasticsearchReturnsEmpty() {
        ReflectionTestUtils.setField(searchServiceImpl, "elasticsearchEnabled", true);
        Long categoryId = createCategory("ES空结果分类");
        createMerchant(categoryId, "数据库火锅店", "数据库地址", "db.jpg");
        when(merchantSearchRepository.search(eq("火锅"), eq(10), eq(null))).thenReturn(List.of());

        Map<String, Object> result = searchService.searchAll("火锅", 1, 10);
        List<Map<String, Object>> merchants = (List<Map<String, Object>>) result.get("merchants");

        assertTrue(merchants.isEmpty());
    }

    @Test
    @DisplayName("商户搜索支持后端按评分和评价数排序")
    @SuppressWarnings("unchecked")
    void searchAllSortsMerchantsByRatingOnBackend() {
        Long categoryId = createCategory("搜索评分排序分类");
        Long low = createMerchant(categoryId, "星辰排序火锅低分", "低分路", "low.jpg");
        Long highFew = createMerchant(categoryId, "星辰排序火锅高分少评", "少评路", "few.jpg");
        Long highMany = createMerchant(categoryId, "星辰排序火锅高分多评", "多评路", "many.jpg");
        createReview(low, 3);
        createReview(highFew, 5);
        createReview(highMany, 5);
        createReview(highMany, 5);

        Map<String, Object> result = searchService.searchAll("星辰排序", 1, 10, categoryId, "rating", null, null);
        List<Map<String, Object>> merchants = (List<Map<String, Object>>) result.get("merchants");

        assertEquals(highMany, merchants.get(0).get("id"));
        assertEquals(highFew, merchants.get(1).get("id"));
        assertEquals(low, merchants.get(2).get("id"));
    }

    @Test
    @DisplayName("商户搜索支持后端按距离排序并返回距离")
    @SuppressWarnings("unchecked")
    void searchAllSortsMerchantsByDistanceOnBackend() {
        Long categoryId = createCategory("搜索附近排序分类");
        Long near = createMerchant(categoryId, "星河附近咖啡近店", "近店路", "near.jpg",
                java.time.LocalTime.of(9, 0), java.time.LocalTime.of(22, 0),
                new java.math.BigDecimal("39.904300"), new java.math.BigDecimal("116.407500"));
        Long far = createMerchant(categoryId, "星河附近咖啡远店", "远店路", "far.jpg",
                java.time.LocalTime.of(9, 0), java.time.LocalTime.of(22, 0),
                new java.math.BigDecimal("39.920000"), new java.math.BigDecimal("116.430000"));

        Map<String, Object> result = searchService.searchAll("星河附近", 1, 10, categoryId, "nearby",
                new java.math.BigDecimal("39.904200"), new java.math.BigDecimal("116.407400"));
        List<Map<String, Object>> merchants = (List<Map<String, Object>>) result.get("merchants");

        assertEquals(near, merchants.get(0).get("id"));
        assertEquals(far, merchants.get(1).get("id"));
        assertTrue(((Number) merchants.get(0).get("distanceKm")).doubleValue()
                < ((Number) merchants.get(1).get("distanceKm")).doubleValue());
    }

    @Test
    @DisplayName("商户索引同步会写入营业时间和评分字段")
    void merchantIndexSyncIncludesBusinessFields() {
        clearInvocations(merchantSearchRepository);
        Long categoryId = createCategory("索引经营字段分类");
        Long merchantId = createMerchant(categoryId, "索引字段火锅", "索引路", "index.jpg",
                java.time.LocalTime.of(9, 15), java.time.LocalTime.of(21, 45));
        createReview(merchantId, 5);
        createReview(merchantId, 4);

        merchantSearchIndexService.syncMerchant(merchantMapper.selectById(merchantId));

        ArgumentCaptor<MerchantSearchDocument> captor = ArgumentCaptor.forClass(MerchantSearchDocument.class);
        verify(merchantSearchRepository).save(captor.capture());
        MerchantSearchDocument document = captor.getValue();
        assertEquals("09:15-21:45", document.getBusinessHours());
        assertEquals(4.5, document.getAvgRating(), 0.001);
        assertEquals(2, document.getReviewCount());
    }

    private Long createCategory() {
        return createCategory("搜索测试分类");
    }

    private Long createCategory(String name) {
        Category category = new Category();
        category.setName(name);
        category.setSortOrder(1);
        categoryMapper.insert(category);
        return category.getId();
    }

    private void createKeyword(String keyword, int count) {
        SearchKeyword searchKeyword = new SearchKeyword();
        searchKeyword.setKeyword(keyword);
        searchKeyword.setSearchCount(count);
        searchKeywordMapper.insert(searchKeyword);
    }

    private Long createMerchant(Long categoryId, String name, String address, String cover) {
        return createMerchant(categoryId, name, address, cover, null, null);
    }

    private Long createMerchant(Long categoryId, String name, String address, String cover,
                                java.time.LocalTime openingTime, java.time.LocalTime closingTime) {
        return createMerchant(categoryId, name, address, cover, openingTime, closingTime,
                new java.math.BigDecimal("39.904200"), new java.math.BigDecimal("116.407400"));
    }

    private Long createMerchant(Long categoryId, String name, String address, String cover,
                                java.time.LocalTime openingTime, java.time.LocalTime closingTime,
                                java.math.BigDecimal latitude, java.math.BigDecimal longitude) {
        Merchant merchant = new Merchant();
        merchant.setName(name);
        merchant.setCategoryId(categoryId);
        merchant.setAddress(address);
        merchant.setPhone("010-12345678");
        merchant.setOpeningTime(openingTime);
        merchant.setClosingTime(closingTime);
        merchant.setCoverImage(cover);
        merchant.setLatitude(latitude);
        merchant.setLongitude(longitude);
        merchant.setUserId(1L);
        merchant.setStatus(1);
        merchantMapper.insert(merchant);
        return merchant.getId();
    }

    private void createReview(Long merchantId, int rating) {
        Review review = new Review();
        review.setUserId(1L);
        review.setMerchantId(merchantId);
        review.setRating(rating);
        review.setContent("搜索评分展示评价");
        reviewMapper.insert(review);
    }

    private void createPost(String title, String content, int likeCount, int viewCount) {
        Post post = new Post();
        post.setUserId(1L);
        post.setTitle(title);
        post.setContent(content);
        post.setCoverImage("post.jpg");
        post.setLikeCount(likeCount);
        post.setViewCount(viewCount);
        post.setStatus(1);
        postMapper.insert(post);
    }

    private void createUser(String username, String phone) {
        User user = new User();
        user.setUsername(username);
        user.setPassword("pwd");
        user.setPhone(phone);
        user.setAvatar("avatar.jpg");
        user.setRole(0);
        user.setStatus(0);
        userMapper.insert(user);
    }
}
