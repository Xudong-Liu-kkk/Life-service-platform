package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalTime;

/**
 * 商家实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("merchant")
public class Merchant extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;
    private Long categoryId;
    private String address;
    private String phone;

    /** 营业开始时间 */
    private LocalTime openingTime;

    /** 营业结束时间 */
    private LocalTime closingTime;

    private String description;
    private String coverImage;

    /** 商家相册，JSON 数组 */
    private String images;

    /** 纬度 */
    private java.math.BigDecimal latitude;

    /** 经度 */
    private java.math.BigDecimal longitude;

    private Long userId;

    /** 0=待审核, 1=已通过, 2=已拒绝 */
    private Integer status;
}
