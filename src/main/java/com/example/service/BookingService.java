package com.example.service;

import com.example.dto.BookingCreateDTO;
import com.example.vo.BookingVO;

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
