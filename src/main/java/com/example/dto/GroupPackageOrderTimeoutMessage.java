package com.example.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 团购订单超时检查消息体
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GroupPackageOrderTimeoutMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long orderId;
}
