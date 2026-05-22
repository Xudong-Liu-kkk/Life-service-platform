package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("group_package")
public class GroupPackage extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long merchantId;
    private String title;
    private String content;
    private BigDecimal originalPrice;
    private BigDecimal salePrice;
    private Integer stock;
    private Integer soldCount;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    /** 0=下架, 1=上架 */
    private Integer status;
}
