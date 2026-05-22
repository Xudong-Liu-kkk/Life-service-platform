package com.example.search;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.elasticsearch.ElasticsearchClientAutoConfiguration;
import org.springframework.boot.autoconfigure.elasticsearch.ElasticsearchProperties;
import org.springframework.boot.autoconfigure.elasticsearch.ElasticsearchRestClientAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.junit.jupiter.api.Assertions.assertFalse;

class ElasticsearchMerchantSearchRepositoryIntegrationTest {

    @Test
    @DisplayName("Java ES 仓储可以搜到海底捞")
    void searchSeaDredgeFromElasticsearch() {
        Assumptions.assumeTrue(isElasticsearchRunning(), "本地 Elasticsearch 未启动，跳过集成验证");

        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        ElasticsearchRestClientAutoConfiguration.class,
                        ElasticsearchClientAutoConfiguration.class))
                .withBean(ElasticsearchProperties.class, ElasticsearchProperties::new)
                .withUserConfiguration(ElasticsearchMerchantSearchRepository.class)
                .withPropertyValues(
                        "spring.elasticsearch.uris=http://localhost:9200",
                        "search.elasticsearch.enabled=true")
                .run(context -> {
                    ElasticsearchMerchantSearchRepository repository =
                            context.getBean(ElasticsearchMerchantSearchRepository.class);
                    assertFalse(repository.search("海底捞", 10, null).isEmpty());
                });
    }

    private boolean isElasticsearchRunning() {
        try {
            new java.net.URI("http://localhost:9200").toURL().openConnection().connect();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
