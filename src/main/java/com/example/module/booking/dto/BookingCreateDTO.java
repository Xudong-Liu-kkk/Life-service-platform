package com.example.module.booking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class BookingCreateDTO {

    @NotNull(message = "商家ID不能为空")
    private Long merchantId;

    @NotNull(message = "预约时间不能为空")
    private LocalDateTime bookingTime;

    @NotNull(message = "人数不能为空")
    private Integer guestCount;

    @NotBlank(message = "联系人不能为空")
    private String contactName;

    @NotBlank(message = "联系电话不能为空")
    private String contactPhone;

    private String remark;
}
