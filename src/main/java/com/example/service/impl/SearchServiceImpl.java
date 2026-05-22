package com.example.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.entity.*;
import com.example.mapper.*;
import com.example.search.MerchantSearchRepository;
import com.example.service.SearchService;
import com.example.vo.SearchKeywordVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class SearchServiceImpl implements SearchService {
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    @Autowired private SearchKeywordMapper searchKeywordMapper;
    @Autowired private MerchantMapper merchantMapper;
    @Autowired private CategoryMapper categoryMapper;
    @Autowired private PostMapper postMapper;
    @Autowired private UserMapper userMapper;
    @Autowired private ReviewMapper reviewMapper;
    @Autowired private ObjectProvider<MerchantSearchRepository> merchantSearchRepositoryProvider;
    @Value("${search.elasticsearch.enabled:false}")
    private boolean elasticsearchEnabled;

    @Override
    public List<SearchKeywordVO> getHotKeywords(int limit) {
        return searchKeywordMapper.selectList(
                new LambdaQueryWrapper<SearchKeyword>()
                        .orderByDesc(SearchKeyword::getSearchCount)
                        .last("LIMIT " + limit))
                .stream().map(k -> SearchKeywordVO.builder()
                        .keyword(k.getKeyword()).searchCount(k.getSearchCount()).build())
                .collect(Collectors.toList());
    }

    @Override
    public List<String> suggest(String keyword, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 20));
        String normalized = keyword == null ? "" : keyword.trim();
        LinkedHashSet<String> suggestions = new LinkedHashSet<>();

        // 搜索建议先用历史热词，再补商户名称联想，保证输入框联想既常用又贴近商户。
        LambdaQueryWrapper<SearchKeyword> keywordWrapper = new LambdaQueryWrapper<SearchKeyword>()
                .orderByDesc(SearchKeyword::getSearchCount)
                .last("LIMIT " + safeLimit);
        if (!normalized.isBlank()) {
            keywordWrapper.like(SearchKeyword::getKeyword, normalized);
        }
        searchKeywordMapper.selectList(keywordWrapper).forEach(item -> addSuggestion(suggestions, item.getKeyword(), safeLimit));

        if (!normalized.isBlank() && suggestions.size() < safeLimit) {
            searchMerchantSuggestions(normalized, safeLimit - suggestions.size())
                    .forEach(item -> addSuggestion(suggestions, item, safeLimit));
        }
        return new ArrayList<>(suggestions);
    }

    @Override
    public List<Map<String, Object>> merchantSuggestions(String keyword, int limit, Long merchantCategoryId) {
        int safeLimit = Math.max(1, Math.min(limit, 20));
        String normalized = keyword == null ? "" : keyword.trim();
        if (normalized.isBlank()) {
            return List.of();
        }

        MerchantSearchRepository repository = merchantSearchRepositoryProvider.getIfAvailable();
        if (repository != null) {
            try {
                List<Map<String, Object>> esResults = repository.search(normalized, safeLimit, merchantCategoryId);
                if (elasticsearchEnabled || !esResults.isEmpty()) {
                    return esResults.stream()
                            .map(item -> normalizeMerchantSuggestion(item, normalized))
                            .map(this::enrichMerchantCard)
                            .sorted(resultComparator())
                            .collect(Collectors.toList());
                }
            } catch (RuntimeException ignored) {
                // ES 建议不可用时走数据库，输入框联想不能因为索引异常整体失效。
            }
        }

        LambdaQueryWrapper<Merchant> merchantWrapper = new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getStatus, 1)
                .like(Merchant::getName, normalized);
        if (merchantCategoryId != null) {
            merchantWrapper.eq(Merchant::getCategoryId, merchantCategoryId);
        }
        merchantWrapper.last("LIMIT " + safeLimit);

        return merchantMapper.selectList(merchantWrapper)
                .stream()
                .map(merchant -> buildMerchantCard(merchant, normalized))
                .sorted(resultComparator())
                .collect(Collectors.toList());
    }

    @Override
    public void recordSearch(String keyword) {
        if (keyword == null || keyword.isBlank()) return;
        String normalized = keyword.trim();
        LambdaUpdateWrapper<SearchKeyword> w = new LambdaUpdateWrapper<>();
        w.setSql("search_count = search_count + 1").eq(SearchKeyword::getKeyword, normalized);
        if (searchKeywordMapper.update(null, w) == 0) {
            SearchKeyword kw = new SearchKeyword();
            kw.setKeyword(normalized); kw.setSearchCount(1);
            searchKeywordMapper.insert(kw);
        }
    }

    @Override
    public Map<String, Object> searchAll(String keyword, int page, int size) {
        return searchAll(keyword, page, size, null);
    }

    @Override
    public Map<String, Object> searchAll(String keyword, int page, int size, Long merchantCategoryId) {
        return searchAll(keyword, page, size, merchantCategoryId, "latest", null, null);
    }

    @Override
    public Map<String, Object> searchAll(String keyword, int page, int size, Long merchantCategoryId,
                                         String sortBy, BigDecimal lat, BigDecimal lng) {
        String normalized = keyword == null ? "" : keyword.trim();
        if (normalized.isBlank()) {
            // 空关键词直接返回空结构，前端可以据此展示历史搜索和热门搜索。
            Map<String, Object> empty = new HashMap<>();
            empty.put("merchants", List.of());
            empty.put("posts", List.of());
            empty.put("users", List.of());
            empty.put("all", List.of());
            empty.put("merchantCategories", List.of());
            empty.put("total", 0);
            return empty;
        }
        int safeSize = Math.max(1, Math.min(size, 50));
        String normalizedSort = normalizeMerchantSort(sortBy, lat, lng);

        // 商户结果优先走 ES；如果 ES 不可用，再回退数据库。
        List<Map<String, Object>> merchants = searchMerchants(normalized, safeSize, merchantCategoryId, normalizedSort, lat, lng);
        List<Map<String, Object>> merchantCategories = buildMerchantCategories(merchants);

        // 笔记和用户仍然走数据库查询，当前搜索页的重点还是商户检索。
        List<Map<String, Object>> posts = postMapper.selectList(
                new LambdaQueryWrapper<Post>()
                        .eq(Post::getStatus, 1)
                        .like(Post::getTitle, normalized)
                        .last("LIMIT " + safeSize))
                .stream().map(p -> {
                    Map<String, Object> r = new HashMap<>();
                    r.put("type", "post"); r.put("id", p.getId());
                    r.put("title", p.getTitle()); r.put("subtitle", "笔记");
                    r.put("desc", p.getContent());
                    r.put("cover", p.getCoverImage()); r.put("userId", p.getUserId());
                    r.put("likeCount", p.getLikeCount() == null ? 0 : p.getLikeCount());
                    r.put("viewCount", p.getViewCount() == null ? 0 : p.getViewCount());
                    r.put("score", postScore(p, normalized));
                    return r;
                })
                .sorted(resultComparator())
                .collect(Collectors.toList());

        List<Map<String, Object>> users = userMapper.selectList(
                new LambdaQueryWrapper<User>()
                        .like(User::getUsername, normalized)
                        .last("LIMIT " + safeSize))
                .stream().map(u -> {
                    Map<String, Object> r = new HashMap<>();
                    r.put("type", "user"); r.put("id", u.getId());
                    r.put("title", u.getUsername());
                    r.put("subtitle", "用户");
                    r.put("desc", maskPhone(u.getPhone()));
                    r.put("cover", u.getAvatar());
                    r.put("score", userScore(u, normalized));
                    return r;
                })
                .sorted(resultComparator())
                .collect(Collectors.toList());

        // 合并后再分页，保证商户、用户、笔记按统一规则参与排序。
        List<Map<String, Object>> all = new ArrayList<>();
        all.addAll(merchants); all.addAll(posts); all.addAll(users);
        all = all.stream()
                .sorted(resultComparator())
                .skip((long) Math.max(0, page - 1) * safeSize)
                .limit(safeSize)
                .collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("merchants", merchants);
        result.put("posts", posts);
        result.put("users", users);
        result.put("all", all);
        result.put("merchantCategories", merchantCategories);
        result.put("total", all.size());
        return result;
    }

    private List<Map<String, Object>> searchMerchants(String normalized, int safeSize, Long merchantCategoryId,
                                                      String sortBy, BigDecimal lat, BigDecimal lng) {
        MerchantSearchRepository repository = merchantSearchRepositoryProvider.getIfAvailable();
        if (repository != null) {
            try {
                // ES 负责商户模糊匹配和高亮，返回的是比数据库更适合搜索页展示的候选集。
                List<Map<String, Object>> esResults = repository.search(normalized, merchantFetchSize(safeSize, sortBy), merchantCategoryId);
                if (elasticsearchEnabled) {
                    return esResults.stream()
                            .map(this::enrichMerchantCard)
                            .map(item -> enrichDistance(item, lat, lng))
                            .sorted(merchantComparator(sortBy))
                            .limit(safeSize)
                            .collect(Collectors.toList());
                }
                if (!esResults.isEmpty()) {
                    return esResults.stream()
                            .map(this::enrichMerchantCard)
                            .map(item -> enrichDistance(item, lat, lng))
                            .sorted(merchantComparator(sortBy))
                            .limit(safeSize)
                            .collect(Collectors.toList());
                }
            } catch (RuntimeException ignored) {
                // ES 不可用或索引未初始化时走数据库兜底。
            }
        }

        // 数据库兜底：只让商户名称作为搜索命中来源，避免地址干扰相关性。
        LambdaQueryWrapper<Merchant> merchantWrapper = new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getStatus, 1)
                .like(Merchant::getName, normalized);
        if (merchantCategoryId != null) {
            merchantWrapper.eq(Merchant::getCategoryId, merchantCategoryId);
        }
        merchantWrapper.last("LIMIT " + merchantFetchSize(safeSize, sortBy));

        return merchantMapper.selectList(merchantWrapper)
                .stream().map(m -> buildMerchantCard(m, normalized))
                .map(item -> enrichDistance(item, lat, lng))
                .sorted(merchantComparator(sortBy))
                .limit(safeSize)
                .collect(Collectors.toList());
    }

    private Map<String, Object> buildMerchantCard(Merchant merchant, String keyword) {
        Map<String, Object> r = new HashMap<>();
        Category category = merchant.getCategoryId() == null ? null : categoryMapper.selectById(merchant.getCategoryId());
        // 搜索卡片尽量自己带齐展示字段，避免结果页再回表补字段。
        r.put("type", "merchant");
        r.put("id", merchant.getId());
        r.put("title", merchant.getName());
        r.put("name", merchant.getName());
        r.put("subtitle", "商户");
        r.put("desc", merchant.getAddress());
        r.put("address", merchant.getAddress());
        r.put("cover", merchant.getCoverImage());
        r.put("coverImage", merchant.getCoverImage());
        r.put("categoryId", merchant.getCategoryId());
        r.put("categoryName", category == null ? null : category.getName());
        r.put("latitude", merchant.getLatitude());
        r.put("longitude", merchant.getLongitude());
        r.put("businessHours", formatBusinessHours(merchant));
        r.put("createdAt", merchant.getCreatedAt());
        r.put("highlightTitle", highlight(merchant.getName(), keyword));
        r.put("avgRating", computeAvgRating(merchant.getId()));
        r.put("reviewCount", computeReviewCount(merchant.getId()));
        r.put("score", merchantScore(merchant, keyword));
        return r;
    }

    private Map<String, Object> normalizeMerchantSuggestion(Map<String, Object> item, String keyword) {
        Map<String, Object> result = new HashMap<>(item);
        Object title = result.getOrDefault("title", result.get("name"));
        // ES 返回字段名和前端期望字段名不一定一致，这里统一成搜索页通用结构。
        result.put("type", "merchant");
        result.put("title", title);
        result.put("name", result.getOrDefault("name", title));
        result.put("coverImage", result.getOrDefault("coverImage", result.get("cover")));
        result.put("address", result.getOrDefault("address", result.get("desc")));
        result.put("subtitle", result.getOrDefault("subtitle", "商户"));
        result.putIfAbsent("highlightTitle", highlight(String.valueOf(title == null ? "" : title), keyword));
        result.putIfAbsent("score", 0);
        return result;
    }

    private Map<String, Object> enrichMerchantCard(Map<String, Object> item) {
        Object title = item.getOrDefault("title", item.get("name"));
        Object name = item.getOrDefault("name", title);
        Object address = item.getOrDefault("address", item.get("desc"));
        Object coverImage = item.getOrDefault("coverImage", item.get("cover"));

        // ES 返回的结果先补成统一卡片结构，再交给前端直接渲染。
        item.put("type", "merchant");
        item.put("title", title);
        item.put("name", name);
        item.put("subtitle", item.getOrDefault("subtitle", "商户"));
        item.put("desc", item.getOrDefault("desc", address));
        item.put("address", address);
        item.put("cover", item.getOrDefault("cover", coverImage));
        item.put("coverImage", coverImage);
        item.putIfAbsent("businessHours", null);
        item.putIfAbsent("avgRating", 0.0);
        item.putIfAbsent("reviewCount", 0);
        item.putIfAbsent("score", 0);
        return item;
    }

    private Long toLong(Object value) {
        if (value instanceof Long longValue) return longValue;
        if (value instanceof Number numberValue) return numberValue.longValue();
        if (value instanceof String stringValue && !stringValue.isBlank()) {
            try {
                return Long.parseLong(stringValue);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private Double computeAvgRating(Long merchantId) {
        List<Review> reviews = reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                .eq(Review::getMerchantId, merchantId));
        if (reviews.isEmpty()) {
            return 0.0;
        }
        double avg = reviews.stream()
                .map(Review::getRating)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .average()
                .orElse(0);
        return Math.round(avg * 10.0) / 10.0;
    }

    private Integer computeReviewCount(Long merchantId) {
        return Math.toIntExact(reviewMapper.selectCount(new LambdaQueryWrapper<Review>()
                .eq(Review::getMerchantId, merchantId)));
    }

    private Map<String, Object> enrichDistance(Map<String, Object> item, BigDecimal lat, BigDecimal lng) {
        if (lat == null || lng == null) {
            return item;
        }
        BigDecimal merchantLat = toBigDecimal(item.get("latitude"));
        BigDecimal merchantLng = toBigDecimal(item.get("longitude"));
        if (merchantLat == null || merchantLng == null) {
            return item;
        }
        item.put("distanceKm", distanceKm(lat, lng, merchantLat, merchantLng));
        return item;
    }

    private BigDecimal toBigDecimal(Object value) {
        if (value instanceof BigDecimal decimal) return decimal;
        if (value instanceof Number number) return BigDecimal.valueOf(number.doubleValue());
        if (value instanceof String stringValue && !stringValue.isBlank()) {
            try {
                return new BigDecimal(stringValue);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private Double distanceKm(BigDecimal lat1, BigDecimal lng1, BigDecimal lat2, BigDecimal lng2) {
        double earthRadiusKm = 6371.0088;
        double dLat = Math.toRadians(lat2.subtract(lat1).doubleValue());
        double dLng = Math.toRadians(lng2.subtract(lng1).doubleValue());
        double startLat = Math.toRadians(lat1.doubleValue());
        double endLat = Math.toRadians(lat2.doubleValue());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(startLat) * Math.cos(endLat) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double distance = earthRadiusKm * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return BigDecimal.valueOf(distance).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private String formatBusinessHours(Merchant merchant) {
        if (merchant.getOpeningTime() == null || merchant.getClosingTime() == null) {
            return null;
        }
        return merchant.getOpeningTime().format(TIME_FORMATTER) + "-" + merchant.getClosingTime().format(TIME_FORMATTER);
    }

    private List<String> searchMerchantSuggestions(String normalized, int limit) {
        MerchantSearchRepository repository = merchantSearchRepositoryProvider.getIfAvailable();
        if (repository != null) {
            try {
                // 输入框建议优先用 ES 里的商户名称模糊匹配，命中会更快更准。
                List<String> names = repository.search(normalized, limit, null).stream()
                        .map(item -> String.valueOf(item.getOrDefault("title", "")))
                        .filter(value -> !value.isBlank())
                        .collect(Collectors.toList());
                if (elasticsearchEnabled || !names.isEmpty()) {
                    return names;
                }
            } catch (RuntimeException ignored) {
                // ES 异常时再退回数据库，保证搜索建议可用。
            }
        }
        return merchantMapper.selectList(new LambdaQueryWrapper<Merchant>()
                        .eq(Merchant::getStatus, 1)
                        .like(Merchant::getName, normalized)
                        .last("LIMIT " + Math.max(1, limit)))
                .stream()
                .map(Merchant::getName)
                .collect(Collectors.toList());
    }

    private List<Map<String, Object>> buildMerchantCategories(List<Map<String, Object>> merchants) {
        Map<Long, Map<String, Object>> categories = new LinkedHashMap<>();
        for (Map<String, Object> merchant : merchants) {
            Object categoryIdValue = merchant.get("categoryId");
            if (!(categoryIdValue instanceof Long categoryId)) continue;
            categories.computeIfAbsent(categoryId, id -> {
                Map<String, Object> item = new HashMap<>();
                item.put("id", id);
                item.put("name", merchant.getOrDefault("categoryName", "商户"));
                item.put("count", 0);
                return item;
            });
            Map<String, Object> item = categories.get(categoryId);
            item.put("count", ((Integer) item.get("count")) + 1);
        }
        return new ArrayList<>(categories.values());
    }

    private void addSuggestion(Set<String> suggestions, String value, int limit) {
        if (suggestions.size() >= limit || value == null || value.isBlank()) return;
        suggestions.add(value.trim());
    }

    private int merchantScore(Merchant merchant, String keyword) {
        int score = 0;
        if (contains(merchant.getName(), keyword)) score += 80;
        return score;
    }

    private int postScore(Post post, String keyword) {
        int score = 0;
        if (contains(post.getTitle(), keyword)) score += 70;
        score += Math.min(post.getLikeCount() == null ? 0 : post.getLikeCount(), 50);
        score += Math.min((post.getViewCount() == null ? 0 : post.getViewCount()) / 10, 30);
        return score;
    }

    private int userScore(User user, String keyword) {
        return contains(user.getUsername(), keyword) ? 60 : 0;
    }

    private boolean contains(String source, String keyword) {
        return source != null && keyword != null && source.toLowerCase().contains(keyword.toLowerCase());
    }

    private String highlight(String source, String keyword) {
        if (source == null || keyword == null || keyword.isBlank()) {
            return source;
        }
        return source.replace(keyword, "<mark>" + keyword + "</mark>");
    }

    private String maskPhone(String phone) {
        if (phone == null) return "";
        return phone.replaceAll("(\\d{3})\\d{4}(\\d{4})", "$1****$2");
    }

    private Comparator<Map<String, Object>> resultComparator() {
        return Comparator
                .comparing((Map<String, Object> item) -> ((Number) item.getOrDefault("score", 0)).intValue())
                .reversed()
                .thenComparing(item -> String.valueOf(item.getOrDefault("title", "")));
    }

    private String normalizeMerchantSort(String sortBy, BigDecimal lat, BigDecimal lng) {
        if ("nearby".equals(sortBy) && lat != null && lng != null) {
            return "nearby";
        }
        if ("rating".equals(sortBy)) {
            return "rating";
        }
        return "latest";
    }

    private Comparator<Map<String, Object>> merchantComparator(String sortBy) {
        if ("nearby".equals(sortBy)) {
            return Comparator
                    .comparingDouble((Map<String, Object> item) -> numberValue(item.get("distanceKm"), Double.MAX_VALUE))
                    .thenComparing(resultComparator());
        }
        if ("rating".equals(sortBy)) {
            return Comparator
                    .comparingDouble((Map<String, Object> item) -> numberValue(item.get("avgRating"), 0)).reversed()
                    .thenComparing(Comparator.comparingDouble((Map<String, Object> item) -> numberValue(item.get("reviewCount"), 0)).reversed())
                    .thenComparing(resultComparator());
        }
        return Comparator
                .comparing((Map<String, Object> item) -> String.valueOf(item.getOrDefault("createdAt", "")), Comparator.reverseOrder())
                .thenComparing(resultComparator());
    }

    private int merchantFetchSize(int safeSize, String sortBy) {
        return "latest".equals(sortBy) ? safeSize : Math.max(safeSize, 200);
    }

    private double numberValue(Object value, double fallback) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof String stringValue && !stringValue.isBlank()) {
            try {
                return Double.parseDouble(stringValue);
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }
}
