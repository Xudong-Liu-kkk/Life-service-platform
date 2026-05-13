package com.example.common;

import lombok.Getter;

/**
 * 业务异常，抛出后由全局异常处理器捕获，返回统一格式
 */
@Getter
public class BusinessException extends RuntimeException {

    /** 状态码 */
    private final int code;

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    public BusinessException(String message) {
        super(message);
        this.code = 400;
    }
}
