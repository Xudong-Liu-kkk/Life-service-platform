package com.example;

import com.example.common.RedisTokenUtil;
import com.example.module.favorite.service.FavoriteService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FavoriteServiceTest {

    @Autowired private FavoriteService favoriteService;
    @MockBean private RedisTokenUtil redisTokenUtil;

    @Test @Order(1) @DisplayName("收藏商家")
    void testToggleFav() {
        boolean result = favoriteService.toggle(1L, 1L);
        assertTrue(result);
    }

    @Test @Order(2) @DisplayName("检查已收藏")
    void testIsFavorited() {
        assertTrue(favoriteService.isFavorited(1L, 1L));
        assertFalse(favoriteService.isFavorited(999L, 1L));
    }

    @Test @Order(3) @DisplayName("取消收藏")
    void testToggleUnfav() {
        boolean result = favoriteService.toggle(1L, 1L);
        assertFalse(result);
    }

    @Test @Order(4) @DisplayName("我的收藏列表——重新收藏后查询")
    void testMyFavorites() {
        // 重新收藏
        favoriteService.toggle(1L, 1L);
        assertTrue(favoriteService.isFavorited(1L, 1L));
    }
}
