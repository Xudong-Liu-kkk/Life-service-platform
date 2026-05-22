package com.example.search;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.DeleteRequest;
import co.elastic.clients.elasticsearch.core.IndexRequest;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.indices.DeleteIndexRequest;
import co.elastic.clients.elasticsearch.indices.CreateIndexRequest;
import co.elastic.clients.elasticsearch.indices.ExistsRequest;
import co.elastic.clients.elasticsearch.core.search.Hit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Elasticsearch 商户搜索实现，商户名是主匹配字段，分类只用于过滤和展示。
 */
@Repository
@ConditionalOnProperty(prefix = "search.elasticsearch", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ElasticsearchMerchantSearchRepository implements MerchantSearchRepository {
    private static final String INDEX = "life_merchant";
    static final String INDEX_ANALYZER = "ik_max_word";
    static final String SEARCH_ANALYZER = "ik_smart";

    private final ElasticsearchClient client;

    public ElasticsearchMerchantSearchRepository(ElasticsearchClient client) {
        this.client = client;
    }

    @Override
    public List<Map<String, Object>> search(String keyword, int limit, Long merchantCategoryId) {
        String normalized = keyword == null ? "" : keyword.trim();
        if (normalized.isBlank()) {
            return List.of();
        }
        try {
            ensureIndex();
            SearchRequest request = SearchRequest.of(s -> s
                    .index(INDEX)
                    .size(Math.max(1, Math.min(limit, 50)))
                    .query(buildSearchQuery(normalized, merchantCategoryId))
                    .highlight(h -> h
                            .preTags("<mark>")
                            .postTags("</mark>")
                            .fields("name", f -> f))
                    .sort(sort -> sort.score(score -> score.order(SortOrder.Desc)))
                    .sort(sort -> sort.field(field -> field.field("createdAt").order(SortOrder.Desc))));
            SearchResponse<MerchantSearchDocument> response = client.search(request, MerchantSearchDocument.class);
            return response.hits().hits().stream()
                    .map(this::toResult)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
        } catch (IOException | RuntimeException e) {
            return List.of();
        }
    }

    @Override
    public void save(MerchantSearchDocument document) {
        if (document == null || document.getId() == null) {
            return;
        }
        try {
            ensureIndex();
            client.index(IndexRequest.of(i -> i
                    .index(INDEX)
                    .id(String.valueOf(document.getId()))
                    .document(document)));
        } catch (IOException e) {
            throw new IllegalStateException("同步商户搜索索引失败", e);
        }
    }

    @Override
    public void delete(Long merchantId) {
        if (merchantId == null) {
            return;
        }
        try {
            client.delete(DeleteRequest.of(d -> d.index(INDEX).id(String.valueOf(merchantId))));
        } catch (IOException e) {
            throw new IllegalStateException("删除商户搜索索引失败", e);
        }
    }

    @Override
    public void recreateIndex() {
        try {
            boolean exists = client.indices().exists(ExistsRequest.of(e -> e.index(INDEX))).value();
            if (exists) {
                client.indices().delete(DeleteIndexRequest.of(d -> d.index(INDEX)));
            }
            createIndex();
        } catch (IOException e) {
            throw new IllegalStateException("重建商户搜索索引失败", e);
        }
    }

    private void ensureIndex() throws IOException {
        boolean exists = client.indices().exists(ExistsRequest.of(e -> e.index(INDEX))).value();
        if (exists) {
            return;
        }
        createIndex();
    }

    private void createIndex() throws IOException {
        client.indices().create(CreateIndexRequest.of(i -> i
                .index(INDEX)
                .mappings(m -> m
                        .properties("id", p -> p.long_(v -> v))
                        .properties("name", p -> p.text(v -> v
                                .analyzer(INDEX_ANALYZER)
                                .searchAnalyzer(SEARCH_ANALYZER)
                                .fields("keyword", f -> f.keyword(k -> k.ignoreAbove(256)))))
                        .properties("categoryId", p -> p.long_(v -> v))
                        .properties("categoryName", p -> p.keyword(v -> v.ignoreAbove(128)))
                        .properties("address", p -> p.keyword(v -> v.ignoreAbove(512)))
                        .properties("coverImage", p -> p.keyword(v -> v.ignoreAbove(512)))
                        .properties("status", p -> p.integer(v -> v))
                        .properties("latitude", p -> p.double_(v -> v))
                        .properties("longitude", p -> p.double_(v -> v))
                        .properties("businessHours", p -> p.keyword(v -> v.ignoreAbove(64)))
                        .properties("avgRating", p -> p.double_(v -> v))
                        .properties("reviewCount", p -> p.integer(v -> v))
                        .properties("createdAt", p -> p.date(v -> v)))));
    }

    private Query buildSearchQuery(String keyword, Long merchantCategoryId) {
        return Query.of(q -> q.bool(b -> {
            BoolQuery.Builder bool = b
                    .filter(f -> f.term(t -> t.field("status").value(FieldValue.of(1))))
                    .should(s -> s.matchPhrasePrefix(m -> m.field("name").query(keyword).boost(5.0f)))
                    .should(s -> s.match(m -> m.field("name").query(keyword).boost(3.0f)))
                    .minimumShouldMatch("1");
            if (merchantCategoryId != null) {
                bool.filter(f -> f.term(t -> t.field("categoryId").value(FieldValue.of(merchantCategoryId))));
            }
            return bool;
        }));
    }

    private Map<String, Object> toResult(Hit<MerchantSearchDocument> hit) {
        MerchantSearchDocument document = hit.source();
        if (document == null) {
            return null;
        }
        Map<String, Object> result = new HashMap<>();
        result.put("type", "merchant");
        result.put("id", document.getId());
        result.put("title", document.getName());
        result.put("highlightTitle", firstHighlight(hit, document.getName()));
        result.put("subtitle", "商户");
        result.put("desc", document.getAddress());
        result.put("cover", document.getCoverImage());
        result.put("categoryId", document.getCategoryId());
        result.put("categoryName", document.getCategoryName());
        result.put("latitude", document.getLatitude());
        result.put("longitude", document.getLongitude());
        result.put("createdAt", document.getCreatedAt());
        result.put("businessHours", document.getBusinessHours());
        result.put("avgRating", document.getAvgRating());
        result.put("reviewCount", document.getReviewCount());
        result.put("score", hit.score() == null ? 0 : Math.round(hit.score() * 100));
        return result;
    }

    private String firstHighlight(Hit<MerchantSearchDocument> hit, String fallback) {
        List<String> values = hit.highlight() == null ? null : hit.highlight().get("name");
        if (values == null || values.isEmpty()) {
            return fallback;
        }
        return values.get(0);
    }
}
