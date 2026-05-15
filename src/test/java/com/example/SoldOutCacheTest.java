package com.example;

import com.example.common.RedisTokenUtil;
import com.example.common.SoldOutCache;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SoldOutCacheTest {

    @Autowired
    private SoldOutCache soldOutCache;

    /** Mock Redis，测试环境无 Redis */
    @MockBean
    private RedisTokenUtil redisTokenUtil;

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () ->
                "jdbc:h2:mem:testdb_cache;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER");
    }

    @Test @DisplayName("初始状态：未售罄")
    void testNotSoldOut() {
        assertFalse(soldOutCache.isSoldOut(1L));
    }

    @Test @DisplayName("标记售罄后返回 true")
    void testMarkSoldOut() {
        soldOutCache.markSoldOut(100L);
        assertTrue(soldOutCache.isSoldOut(100L));
    }

    @Test @DisplayName("未标记的秒杀券不受影响")
    void testOtherUnaffected() {
        soldOutCache.markSoldOut(200L);
        assertFalse(soldOutCache.isSoldOut(300L));
    }

    @Test @DisplayName("清除标记后恢复未售罄")
    void testClear() {
        soldOutCache.markSoldOut(400L);
        soldOutCache.clear(400L);
        assertFalse(soldOutCache.isSoldOut(400L));
    }

    @Test @DisplayName("缓存大小统计")
    void testSize() {
        soldOutCache.markSoldOut(501L);
        soldOutCache.markSoldOut(502L);
        assertTrue(soldOutCache.size() >= 2);
    }
}
