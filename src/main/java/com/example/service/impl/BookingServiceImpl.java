package com.example.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.common.BusinessException;
import com.example.dto.BookingCreateDTO;
import com.example.entity.Booking;
import com.example.mapper.BookingMapper;
import com.example.service.BookingService;
import com.example.vo.BookingVO;
import com.example.entity.Merchant;
import com.example.mapper.MerchantMapper;
import com.example.entity.User;
import com.example.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class BookingServiceImpl implements BookingService {

    @Autowired private BookingMapper bookingMapper;
    @Autowired private MerchantMapper merchantMapper;
    @Autowired private UserMapper userMapper;

    @Override
    public BookingVO create(BookingCreateDTO dto, Long userId) {
        Booking booking = new Booking();
        booking.setMerchantId(dto.getMerchantId());
        booking.setUserId(userId);
        booking.setBookingTime(dto.getBookingTime());
        booking.setGuestCount(dto.getGuestCount());
        booking.setContactName(dto.getContactName());
        booking.setContactPhone(dto.getContactPhone());
        booking.setRemark(dto.getRemark());
        booking.setStatus(0);

        bookingMapper.insert(booking);
        return buildBookingVO(booking);
    }

    @Override
    public List<BookingVO> listMyBookings(Long userId) {
        List<Booking> bookings = bookingMapper.selectList(
                new LambdaQueryWrapper<Booking>()
                        .eq(Booking::getUserId, userId)
                        .orderByDesc(Booking::getCreatedAt));

        return bookings.stream().map(this::buildBookingVO).collect(Collectors.toList());
    }

    @Override
    public List<BookingVO> listByMerchant(Long merchantId, Long userId) {
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null || !merchant.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权查看该商家的预约");
        }

        List<Booking> bookings = bookingMapper.selectList(
                new LambdaQueryWrapper<Booking>()
                        .eq(Booking::getMerchantId, merchantId)
                        .orderByDesc(Booking::getCreatedAt));

        return bookings.stream().map(this::buildBookingVO).collect(Collectors.toList());
    }

    @Override
    public void updateStatus(Long bookingId, Integer status, Long userId) {
        Booking booking = bookingMapper.selectById(bookingId);
        if (booking == null) throw new BusinessException("预约不存在");

        Merchant merchant = merchantMapper.selectById(booking.getMerchantId());
        if (merchant == null || !merchant.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权操作该预约");
        }

        booking.setStatus(status);
        bookingMapper.updateById(booking);
    }

    private BookingVO buildBookingVO(Booking b) {
        String merchantName = "";
        Merchant m = merchantMapper.selectById(b.getMerchantId());
        if (m != null) merchantName = m.getName();

        String userName = "";
        User u = userMapper.selectById(b.getUserId());
        if (u != null) userName = u.getPhone().replaceAll("(\\d{3})\\d{4}(\\d{4})", "$1****$2");

        return BookingVO.builder()
                .id(b.getId()).merchantId(b.getMerchantId()).merchantName(merchantName)
                .userId(b.getUserId()).userName(userName)
                .bookingTime(b.getBookingTime()).guestCount(b.getGuestCount())
                .contactName(b.getContactName()).contactPhone(b.getContactPhone())
                .remark(b.getRemark()).status(b.getStatus()).createdAt(b.getCreatedAt())
                .build();
    }
}
