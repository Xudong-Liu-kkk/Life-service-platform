package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.UserCoupon;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface UserCouponMapper extends BaseMapper<UserCoupon> {

    @Select("SELECT * FROM user_coupon WHERE user_id = #{userId} ORDER BY created_at DESC")
    List<UserCoupon> findByUserId(Long userId);

    @Select("SELECT * FROM user_coupon")
    List<UserCoupon> findAll();
}
