package com.example.module.booking.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.module.booking.entity.Booking;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BookingMapper extends BaseMapper<Booking> {
}
