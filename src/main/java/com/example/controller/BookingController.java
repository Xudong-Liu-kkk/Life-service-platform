package com.example.controller;

import com.example.common.Result;
import com.example.config.AuthInterceptor;
import com.example.dto.BookingCreateDTO;
import com.example.service.BookingService;
import com.example.vo.BookingVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/booking")
public class BookingController {

    @Autowired
    private BookingService bookingService;

    /** 用户预约 */
    @PostMapping
    public Result<BookingVO> create(@Valid @RequestBody BookingCreateDTO dto,
                                    HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        return Result.ok("预约成功，等待商家确认", bookingService.create(dto, userId));
    }

    /** 我的预约 */
    @GetMapping("/my")
    public Result<List<BookingVO>> listMyBookings(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        return Result.ok(bookingService.listMyBookings(userId));
    }

    /** 商家查看预约 */
    @GetMapping
    public Result<List<BookingVO>> listByMerchant(@RequestParam Long merchantId,
                                                   HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        return Result.ok(bookingService.listByMerchant(merchantId, userId));
    }

    /** 商家更新预约状态 */
    @PutMapping("/{id}/status")
    public Result<?> updateStatus(@PathVariable Long id,
                                  @RequestBody Map<String, Integer> body,
                                  HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        bookingService.updateStatus(id, body.get("status"), userId);
        return Result.ok("操作成功");
    }
}
