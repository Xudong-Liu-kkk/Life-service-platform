package com.example.module.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.module.user.entity.User;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户 Mapper——继承 MyBatis-Plus BaseMapper，自带 CRUD 方法
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
}
