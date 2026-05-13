-- ==================== 预约表 ====================
CREATE TABLE IF NOT EXISTS `booking` (
    `id`            BIGINT       AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    `merchant_id`   BIGINT       NOT NULL                COMMENT '商家 ID',
    `user_id`       BIGINT       NOT NULL                COMMENT '用户 ID',
    `booking_time`  DATETIME     NOT NULL                COMMENT '预约时间',
    `guest_count`   INT          NOT NULL DEFAULT 1      COMMENT '人数',
    `contact_name`  VARCHAR(50)  NOT NULL                COMMENT '联系人',
    `contact_phone` VARCHAR(20)  NOT NULL                COMMENT '联系电话',
    `remark`        VARCHAR(500) DEFAULT NULL            COMMENT '备注',
    `status`        TINYINT      NOT NULL DEFAULT 0      COMMENT '0=待确认, 1=已确认, 2=已取消, 3=已完成',
    `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_merchant_id` (`merchant_id`),
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='预约表';
