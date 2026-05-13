-- ==================== 优惠券表 ====================
CREATE TABLE IF NOT EXISTS `coupon` (
    `id`             BIGINT        AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    `merchant_id`    BIGINT        NOT NULL                COMMENT '所属商家 ID',
    `title`          VARCHAR(100)  NOT NULL                COMMENT '优惠券标题',
    `type`           TINYINT       NOT NULL                COMMENT '1=代金券, 2=折扣券, 3=团购套餐',
    `discount_value` DECIMAL(10,2) NOT NULL                COMMENT '优惠面值/折扣率/团购价',
    `threshold`      DECIMAL(10,2) DEFAULT 0               COMMENT '满减门槛金额',
    `original_price` DECIMAL(10,2) DEFAULT NULL            COMMENT '原价',
    `total_qty`      INT           NOT NULL DEFAULT -1     COMMENT '总数量（-1=不限量）',
    `sold_qty`       INT           NOT NULL DEFAULT 0      COMMENT '已售/已领数量',
    `start_time`     DATETIME      NOT NULL                COMMENT '开始时间',
    `end_time`       DATETIME      NOT NULL                COMMENT '结束时间',
    `status`         TINYINT       NOT NULL DEFAULT 0      COMMENT '0=已下架, 1=上架中',
    `description`    TEXT          DEFAULT NULL            COMMENT '使用说明',
    `created_at`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_merchant_id` (`merchant_id`),
    INDEX `idx_status_time` (`status`, `end_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='优惠券/团购表';

-- ==================== 用户优惠券表 ====================
CREATE TABLE IF NOT EXISTS `user_coupon` (
    `id`          BIGINT       AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    `user_id`     BIGINT       NOT NULL                COMMENT '用户 ID',
    `coupon_id`   BIGINT       NOT NULL                COMMENT '优惠券 ID',
    `status`      TINYINT      NOT NULL DEFAULT 0      COMMENT '0=未使用, 1=已使用, 2=已过期',
    `code`        VARCHAR(32)  NOT NULL                COMMENT '核销码',
    `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `used_at`     DATETIME     DEFAULT NULL            COMMENT '使用时间',
    `updated_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_user_id` (`user_id`),
    UNIQUE INDEX `uk_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户优惠券表';
