-- ==================== 收藏表 ====================
CREATE TABLE IF NOT EXISTS `favorite` (
    `id`          BIGINT   AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    `user_id`     BIGINT   NOT NULL COMMENT '用户 ID',
    `merchant_id` BIGINT   NOT NULL COMMENT '商家 ID',
    `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE INDEX `uk_user_merchant` (`user_id`, `merchant_id`),
    INDEX `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='收藏表';
