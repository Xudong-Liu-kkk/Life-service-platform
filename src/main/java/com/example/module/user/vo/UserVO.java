package com.example.module.user.vo;

import lombok.Builder;
import lombok.Data;

/**
 * 返回给前端的用户视图对象（脱敏，不含密码）
 */
@Data
@Builder
public class UserVO {

    /** 用户 ID */
    private Long id;

    /** 用户名 */
    private String username;

    /** 手机号 */
    private String phone;

    /** 头像 URL */
    private String avatar;

    /** 角色 */
    private Integer role;
}
