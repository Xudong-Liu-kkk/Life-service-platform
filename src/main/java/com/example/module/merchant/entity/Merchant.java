package com.example.module.merchant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 商家实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("merchant")
public class Merchant extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 商家名称 */
    private String name;

    /** 所属分类 ID */
    private Long categoryId;

    /** 地址 */
    private String address;

    /** 联系电话 */
    private String phone;

    /** 营业时间 */
    private String businessHours;

    /** 商家简介 */
    private String description;

    /** 封面图片 URL */
    private String coverImage;

    /** 所属用户 ID（商家身份） */
    private Long userId;

    /** 状态：0=待审核, 1=已通过, 2=已拒绝 */
    private Integer status;
}
