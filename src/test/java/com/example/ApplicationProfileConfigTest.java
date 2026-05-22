package com.example;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ApplicationProfileConfigTest {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${spring.datasource.driver-class-name}")
    private String datasourceDriver;

    @Value("${spring.profiles.active:}")
    private String activeProfile;

    @MockBean private com.example.common.RedisTokenUtil redisTokenUtil;

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () ->
                "jdbc:h2:mem:testdb_profile_config;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER");
    }

    @Test
    @DisplayName("测试环境加载 H2 和测试 JWT 配置，不依赖开发环境配置")
    void testProfileUsesTestConfiguration() {
        assertEquals("org.h2.Driver", datasourceDriver);
        assertEquals("TestSecretKeyForJWTTesting-MustBeAtLeast256BitsLong", jwtSecret);
        assertTrue(activeProfile.isEmpty() || activeProfile.contains("test"));
    }
}
