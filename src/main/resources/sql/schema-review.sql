-- ==================== 评价表 ====================
CREATE TABLE IF NOT EXISTS `review` (
    `id`           BIGINT       AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    `user_id`      BIGINT       NOT NULL                COMMENT '评价用户 ID',
    `merchant_id`  BIGINT       NOT NULL                COMMENT '被评价商家 ID',
    `rating`       TINYINT      NOT NULL                COMMENT '评分（1~5 星）',
    `content`      TEXT         DEFAULT NULL            COMMENT '评价内容',
    `images`       VARCHAR(2000) DEFAULT NULL           COMMENT '评价图片，JSON 数组',
    `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_merchant_id` (`merchant_id`),
    INDEX `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评价表';
