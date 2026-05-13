package com.example.module.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 注册请求参数
 */
@Data
public class RegisterDTO {

    /** 手机号 */
    @NotBlank(message = "手机号不能为空")
    private String phone;

    /** 密码 */
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, message = "密码至少6位")
    private String password;

    /** 用户名 */
    @NotBlank(message = "用户名不能为空")
    private String username;

    /** 角色（0=普通用户，1=商家），默认由前端传普通用户 */
    private Integer role;
}
