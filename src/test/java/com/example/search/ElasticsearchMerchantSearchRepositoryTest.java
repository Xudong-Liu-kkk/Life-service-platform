package com.example.search;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ElasticsearchMerchantSearchRepositoryTest {

    @Test
    @DisplayName("商户名称索引使用 IK 中文分词器")
    void merchantNameUsesIkAnalyzer() {
        assertEquals("ik_max_word", ElasticsearchMerchantSearchRepository.INDEX_ANALYZER);
        assertEquals("ik_smart", ElasticsearchMerchantSearchRepository.SEARCH_ANALYZER);
    }

    @Test
    @DisplayName("商户搜索文档可以被 Jackson 反序列化")
    void merchantSearchDocumentIsJacksonDeserializable() throws Exception {
        String json = """
                {"id":4,"name":"海底捞","categoryId":1,"categoryName":"美食","address":"苏州","coverImage":"cover.jpg","status":1,"latitude":31.298886,"longitude":120.585316,"createdAt":"2026-05-13T23:16:46"}
                """;
        MerchantSearchDocument document = new ObjectMapper().readValue(json, MerchantSearchDocument.class);
        assertNotNull(document);
        assertEquals("海底捞", document.getName());
    }
}
