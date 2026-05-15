package com.example.service;

import com.example.dto.LoginDTO;
import com.example.dto.RegisterDTO;
import com.example.vo.UserVO;

import java.util.Map;

/**
 * 用户服务接口
 */
public interface UserService {

    /**
     * 注册——返回新用户信息
     */
    UserVO register(RegisterDTO dto);

    /**
     * 登录——返回 access_token + refresh_token + 用户信息
     */
    Map<String, Object> login(LoginDTO dto);

    /**
     * 刷新 access_token
     */
    String refreshAccessToken(Long userId, String refreshToken);

    /**
     * 查看个人信息
     */
    UserVO getProfile(Long userId);

    /**
     * 修改个人信息
     */
    UserVO updateProfile(Long userId, UserVO vo);

    /**
     * 上传头像——返回头像 URL
     */
    String uploadAvatar(Long userId, String avatarUrl);

    /**
     * 退出登录——清除 Redis 中的 refresh_token
     */
    void logout(Long userId);
}
