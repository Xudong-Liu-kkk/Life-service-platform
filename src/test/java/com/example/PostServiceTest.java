package com.example;

import com.example.common.BusinessException;
import com.example.common.RedisTokenUtil;
import com.example.dto.PostCreateDTO;
import com.example.service.domain.MerchantSyncEventPublisher;
import com.example.service.PostService;
import com.example.vo.PostVO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class PostServiceTest {

    @Autowired private PostService postService;
    @MockBean private RedisTokenUtil redisTokenUtil;
    @MockBean private MerchantSyncEventPublisher merchantSyncEventPublisher;

    private static Long postId;
    private static final Long USER_ID = 1L;

    @Test @Order(1) @DisplayName("发表笔记")
    void testCreate() {
        PostCreateDTO dto = new PostCreateDTO();
        dto.setTitle("发现一家宝藏川菜馆");
        dto.setContent("麻辣鲜香，超级好吃！必点水煮鱼和麻婆豆腐...");
        PostVO vo = postService.create(dto, USER_ID);
        assertNotNull(vo.getId());
        assertEquals(0, vo.getLikeCount());
        postId = vo.getId();
    }

    @Test @Order(2) @DisplayName("笔记流")
    void testFeed() {
        var page = postService.feed(1, 10, USER_ID, null);
        assertEquals(1, page.getTotal());
    }

    @Test @Order(3) @DisplayName("笔记流关键词筛选")
    void testFeedByKeyword() {
        var matched = postService.feed(1, 10, USER_ID, null, "川菜");
        assertEquals(1, matched.getTotal());

        var missed = postService.feed(1, 10, USER_ID, null, "酒店");
        assertEquals(0, missed.getTotal());
    }

    @Test @Order(4) @DisplayName("点赞")
    void testLike() {
        assertTrue(postService.toggleLike(postId, USER_ID));
        PostVO vo = postService.getDetail(postId, USER_ID);
        assertEquals(1, vo.getLikeCount());
        assertTrue(vo.getLiked());
    }

    @Test @Order(5) @DisplayName("取消点赞")
    void testUnlike() {
        assertFalse(postService.toggleLike(postId, USER_ID));
    }

    @Test @Order(6) @DisplayName("我的笔记")
    void testMyPosts() {
        var page = postService.listMyPosts(USER_ID, 1, 10);
        assertEquals(1, page.getTotal());
    }

    @Test @Order(7) @DisplayName("非本人无权删除")
    void testDeleteNoPerm() {
        assertThrows(BusinessException.class, () -> postService.delete(postId, 999L));
    }
}
