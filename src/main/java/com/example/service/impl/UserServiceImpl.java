package com.example.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.common.BusinessException;
import com.example.common.JwtUtil;
import com.example.common.RedisTokenUtil;
import com.example.dto.LoginDTO;
import com.example.dto.RegisterDTO;
import com.example.entity.User;
import com.example.mapper.UserMapper;
import com.example.service.UserService;
import com.example.vo.UserVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 用户服务实现
 */
@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private RedisTokenUtil redisTokenUtil;

    @Override
    public UserVO register(RegisterDTO dto) {
        // 1. 校验手机号是否已注册
        if (userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getPhone, dto.getPhone())) > 0) {
            throw new BusinessException("该手机号已注册");
        }

        // 2. 校验用户名是否已占用
        if (userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, dto.getUsername())) > 0) {
            throw new BusinessException("该用户名已被占用");
        }

        // 3. 创建用户
        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setPhone(dto.getPhone());
        // 角色默认普通用户，如果前端传了就以传的为准
        user.setRole(dto.getRole() != null ? dto.getRole() : 0);
        user.setStatus(0); // 正常状态
        user.setAvatar(null); // 默认无头像

        userMapper.insert(user);

        // 4. 返回视图对象
        return buildUserVO(user);
    }

    @Override
    public Map<String, Object> login(LoginDTO dto) {
        // 1. 根据手机号查用户
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getPhone, dto.getPhone()));
        if (user == null) {
            throw new BusinessException("手机号或密码错误");
        }

        // 2. 检查账号是否被禁用
        if (user.getStatus() == 1) {
            throw new BusinessException("账号已被禁用，请联系客服");
        }

        // 3. 校验密码
        if (!passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            throw new BusinessException("手机号或密码错误");
        }

        // 4. 生成双 token
        String accessToken = jwtUtil.generateAccessToken(user.getId(), user.getRole());
        String refreshToken = redisTokenUtil.generateRefreshToken(user.getId());

        // 5. 组装返回
        Map<String, Object> result = new HashMap<>();
        result.put("accessToken", accessToken);
        result.put("refreshToken", refreshToken);
        result.put("user", buildUserVO(user));
        return result;
    }

    @Override
    public String refreshAccessToken(Long userId, String refreshToken) {
        // 验证 refresh_token
        if (!redisTokenUtil.validateRefreshToken(userId, refreshToken)) {
            throw new BusinessException(401, "refreshToken 无效或已过期，请重新登录");
        }

        // 查用户确认账号状态
        User user = userMapper.selectById(userId);
        if (user == null || user.getStatus() == 1) {
            throw new BusinessException(401, "账号异常，请重新登录");
        }

        // 生成新的 access_token
        return jwtUtil.generateAccessToken(user.getId(), user.getRole());
    }

    @Override
    public UserVO getProfile(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        return buildUserVO(user);
    }

    @Override
    public UserVO updateProfile(Long userId, UserVO vo) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }

        // 只更新允许修改的字段
        if (vo.getUsername() != null) {
            user.setUsername(vo.getUsername());
        }
        if (vo.getPhone() != null) {
            // 检查新手机号是否被其他用户占用
            User existUser = userMapper.selectOne(new LambdaQueryWrapper<User>()
                    .eq(User::getPhone, vo.getPhone())
                    .ne(User::getId, userId));
            if (existUser != null) {
                throw new BusinessException("该手机号已被其他用户使用");
            }
            user.setPhone(vo.getPhone());
        }
        if (vo.getAvatar() != null) {
            user.setAvatar(vo.getAvatar());
        }

        userMapper.updateById(user);
        return buildUserVO(user);
    }

    @Override
    public String uploadAvatar(Long userId, String avatarUrl) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        user.setAvatar(avatarUrl);
        userMapper.updateById(user);
        return avatarUrl;
    }

    @Override
    public void logout(Long userId) {
        // 清除 Redis 中的 refresh_token，使已签发的 refresh_token 失效
        redisTokenUtil.deleteRefreshToken(userId);
    }

    // ========== 内部方法 ==========

    /** 实体 → 视图对象 */
    private UserVO buildUserVO(User user) {
        return UserVO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .phone(user.getPhone())
                .avatar(user.getAvatar())
                .role(user.getRole())
                .build();
    }
}
