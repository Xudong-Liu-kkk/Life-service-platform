package com.example;

import com.example.common.RedisTokenUtil;
import com.example.service.FollowService;
import org.junit.jupiter.api.*;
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
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FollowServiceTest {

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () ->
                "jdbc:h2:mem:testdb_follow;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER");
    }

    @Autowired private FollowService followService;
    @MockBean private RedisTokenUtil redisTokenUtil;

    @Test @Order(1) @DisplayName("关注用户")
    void testFollow() { assertTrue(followService.toggle(2L, 1L)); }

    @Test @Order(2) @DisplayName("取消关注")
    void testUnfollow() { assertFalse(followService.toggle(2L, 1L)); }

    @Test @Order(3) @DisplayName("重新关注")
    void testReFollow() { assertTrue(followService.toggle(2L, 1L)); }
}
