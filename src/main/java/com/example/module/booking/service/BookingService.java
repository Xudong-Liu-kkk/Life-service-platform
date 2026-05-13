package com.example.module.booking.service;

import com.example.module.booking.dto.BookingCreateDTO;
import com.example.module.booking.vo.BookingVO;

import java.util.List;

public interface BookingService {

    /** 用户预约 */
    BookingVO create(BookingCreateDTO dto, Long userId);

    /** 我的预约 */
    List<BookingVO> listMyBookings(Long userId);

    /** 商家查看预约 */
    List<BookingVO> listByMerchant(Long merchantId, Long userId);

    /** 商家更新状态 */
    void updateStatus(Long bookingId, Integer status, Long userId);
}
