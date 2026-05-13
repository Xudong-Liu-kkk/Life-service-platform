package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.User;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户 Mapper——继承 MyBatis-Plus BaseMapper，自带 CRUD 方法
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
}
