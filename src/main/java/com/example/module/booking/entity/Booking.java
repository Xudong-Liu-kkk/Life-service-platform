package com.example.module.booking.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("booking")
public class Booking extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long merchantId;
    private Long userId;
    private LocalDateTime bookingTime;
    private Integer guestCount;
    private String contactName;
    private String contactPhone;
    private String remark;

    /** 0=待确认, 1=已确认, 2=已取消, 3=已完成 */
    private Integer status;
}
