package com.example.controller;
import com.example.common.UserContext;

import com.example.common.Result;
import com.example.dto.LoginDTO;
import com.example.dto.RegisterDTO;
import com.example.service.UserService;
import com.example.vo.UserVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 用户控制器——5 个 API 端点
 */
@RestController
@RequestMapping("/api/user")
public class UserController {

    @Autowired
    private UserService userService;

    /**
     * 注册
     */
    @PostMapping("/register")
    public Result<UserVO> register(@Valid @RequestBody RegisterDTO dto) {
        UserVO vo = userService.register(dto);
        return Result.ok("注册成功", vo);
    }

    /**
     * 登录
     */
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody LoginDTO dto) {
        Map<String, Object> result = userService.login(dto);
        return Result.ok("登录成功", result);
    }

    /**
     * 刷新 access_token
     */
    @PostMapping("/refresh")
    public Result<Map<String, String>> refreshToken(@RequestHeader("Refresh-Token") String refreshToken,
                                                     HttpServletRequest request) {
        Long userId = UserContext.getUserId();
        String newAccessToken = userService.refreshAccessToken(userId, refreshToken);
        return Result.ok(Map.of("accessToken", newAccessToken));
    }

    /**
     * 查看个人信息
     */
    @GetMapping("/profile")
    public Result<UserVO> profile(HttpServletRequest request) {
        Long userId = UserContext.getUserId();
        UserVO vo = userService.getProfile(userId);
        return Result.ok(vo);
    }

    /**
     * 修改个人信息
     */
    @PutMapping("/profile")
    public Result<UserVO> updateProfile(@Valid @RequestBody UserVO vo,
                                        HttpServletRequest request) {
        Long userId = UserContext.getUserId();
        UserVO updated = userService.updateProfile(userId, vo);
        return Result.ok("修改成功", updated);
    }

    /**
     * 上传头像
     */
    @PostMapping("/avatar")
    public Result<String> uploadAvatar(@RequestBody Map<String, String> body,
                                       HttpServletRequest request) {
        Long userId = UserContext.getUserId();
        String avatarUrl = body.get("avatarUrl");
        String url = userService.uploadAvatar(userId, avatarUrl);
        return Result.ok("上传成功", url);
    }

    /**
     * 退出登录——清除服务端 refresh_token
     */
    @PostMapping("/logout")
    public Result<?> logout(HttpServletRequest request) {
        Long userId = UserContext.getUserId();
        userService.logout(userId);
        return Result.ok("已退出登录");
    }
}
