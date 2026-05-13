package com.example;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.common.BusinessException;
import com.example.common.RedisTokenUtil;
import com.example.module.user.dto.LoginDTO;
import com.example.module.user.dto.RegisterDTO;
import com.example.module.user.entity.User;
import com.example.module.user.mapper.UserMapper;
import com.example.module.user.service.UserService;
import com.example.module.user.vo.UserVO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

/**
 * 用户系统——集成测试（H2 内存数据库 + Mock Redis）
 */
@SpringBootTest
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class UserServiceTest {

    @Autowired
    private UserService userService;

    @Autowired
    private UserMapper userMapper;

    /** 测试环境无 Redis，Mock 掉 RedisTokenUtil */
    @MockBean
    private RedisTokenUtil redisTokenUtil;

    private static final String TEST_PHONE = "13800000001";
    private static final String TEST_USERNAME = "testuser";
    private static final String TEST_PASSWORD = "123456";

    // ==================== 注册测试 ====================

    @Test
    @Order(1)
    @DisplayName("注册——正常注册新用户")
    void testRegisterSuccess() {
        RegisterDTO dto = new RegisterDTO();
        dto.setPhone(TEST_PHONE);
        dto.setUsername(TEST_USERNAME);
        dto.setPassword(TEST_PASSWORD);
        dto.setRole(0);

        UserVO vo = userService.register(dto);

        assertNotNull(vo);
        assertNotNull(vo.getId());
        assertEquals(TEST_USERNAME, vo.getUsername());
        assertEquals(TEST_PHONE, vo.getPhone());

        // 数据库确认
        User user = userMapper.selectById(vo.getId());
        assertNotNull(user);
        assertNotEquals(TEST_PASSWORD, user.getPassword());
    }

    @Test
    @Order(2)
    @DisplayName("注册——手机号已存在则抛异常")
    void testRegisterDuplicatePhone() {
        RegisterDTO dto = new RegisterDTO();
        dto.setPhone(TEST_PHONE);
        dto.setUsername("anothername");
        dto.setPassword(TEST_PASSWORD);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.register(dto));
        assertEquals("该手机号已注册", ex.getMessage());
    }

    @Test
    @Order(3)
    @DisplayName("注册——用户名已存在则抛异常")
    void testRegisterDuplicateUsername() {
        RegisterDTO dto = new RegisterDTO();
        dto.setPhone("13800000002");
        dto.setUsername(TEST_USERNAME);
        dto.setPassword(TEST_PASSWORD);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.register(dto));
        assertEquals("该用户名已被占用", ex.getMessage());
    }

    // ==================== 登录测试 ====================

    @Test
    @Order(4)
    @DisplayName("登录——正确手机号和密码")
    void testLoginSuccess() {
        // Mock Redis 生成 refresh_token
        when(redisTokenUtil.generateRefreshToken(anyLong()))
                .thenReturn("mock-refresh-token");

        LoginDTO dto = new LoginDTO();
        dto.setPhone(TEST_PHONE);
        dto.setPassword(TEST_PASSWORD);

        Map<String, Object> result = userService.login(dto);

        assertNotNull(result.get("accessToken"));
        assertNotNull(result.get("refreshToken"));
        assertEquals("mock-refresh-token", result.get("refreshToken"));
        assertNotNull(result.get("user"));
    }

    @Test
    @Order(5)
    @DisplayName("登录——错误密码则抛异常")
    void testLoginWrongPassword() {
        LoginDTO dto = new LoginDTO();
        dto.setPhone(TEST_PHONE);
        dto.setPassword("wrongpassword");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.login(dto));
        assertEquals("手机号或密码错误", ex.getMessage());
    }

    @Test
    @Order(6)
    @DisplayName("登录——不存在的手机号则抛异常")
    void testLoginNonexistentPhone() {
        LoginDTO dto = new LoginDTO();
        dto.setPhone("13900000000");
        dto.setPassword(TEST_PASSWORD);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.login(dto));
        assertEquals("手机号或密码错误", ex.getMessage());
    }

    // ==================== 个人信息测试 ====================

    @Test
    @Order(7)
    @DisplayName("查看个人信息——正常")
    void testGetProfile() {
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getPhone, TEST_PHONE));

        UserVO vo = userService.getProfile(user.getId());

        assertNotNull(vo);
        assertEquals(TEST_USERNAME, vo.getUsername());
    }
}
