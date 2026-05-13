package com.example.module.booking.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class BookingVO {

    private Long id;
    private Long merchantId;
    private String merchantName;
    private Long userId;
    private String userName;
    private LocalDateTime bookingTime;
    private Integer guestCount;
    private String contactName;
    private String contactPhone;
    private String remark;
    private Integer status;
    private LocalDateTime createdAt;
}
