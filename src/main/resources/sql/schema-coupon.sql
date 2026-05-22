-- ==================== 优惠券表（普通券） ====================
-- coupon_type: 0=普通券（直接领取，不限量）, 1=秒杀券（需关联 seckill_coupon 表）
-- 普通券无库存字段，秒杀券的库存由 seckill_coupon 表管理
CREATE TABLE IF NOT EXISTS `coupon` (
    `id`             BIGINT        AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    `merchant_id`    BIGINT        NOT NULL                COMMENT '所属商家 ID',
    `title`          VARCHAR(100)  NOT NULL                COMMENT '优惠券标题',
    `type`           TINYINT       NOT NULL                COMMENT '券类别：1=代金券, 2=折扣券',
    `coupon_type`    TINYINT       NOT NULL DEFAULT 0      COMMENT '券类型：0=普通券, 1=秒杀券',
    `discount_value` DECIMAL(10,2) NOT NULL                COMMENT '优惠面值/折扣率',
    `threshold`      DECIMAL(10,2) DEFAULT 0               COMMENT '满减门槛金额',
    `start_time`     DATETIME      NOT NULL                COMMENT '有效期开始',
    `end_time`       DATETIME      NOT NULL                COMMENT '有效期结束',
    `status`         TINYINT       NOT NULL DEFAULT 1      COMMENT '0=已下架, 1=上架中',
    `description`    TEXT          DEFAULT NULL            COMMENT '使用说明',
    `created_at`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_merchant_id` (`merchant_id`),
    INDEX `idx_status_time` (`status`, `end_time`),
    INDEX `idx_coupon_type` (`coupon_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='优惠券表';

-- ==================== 秒杀券表 ====================
-- 关联 coupon 表，包含限量库存和秒杀价格，通过 coupon_id 关联普通券
-- total_qty 是活动总库存；remaining_qty 是 MySQL 最终态剩余库存，抢购入口先扣 Redis，MQ 落订单时再扣这里
CREATE TABLE IF NOT EXISTS `seckill_coupon` (
    `id`             BIGINT        AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    `coupon_id`      BIGINT        NOT NULL                COMMENT '关联的优惠券 ID（coupon 表）',
    `seckill_price`  DECIMAL(10,2) NOT NULL                COMMENT '秒杀价格',
    `total_qty`      INT           NOT NULL                COMMENT '秒杀库存总量',
    `remaining_qty`  INT           NOT NULL                COMMENT 'MySQL 最终态剩余库存',
    `start_time`     DATETIME      NOT NULL                COMMENT '秒杀开始时间',
    `end_time`       DATETIME      NOT NULL                COMMENT '秒杀结束时间',
    `status`         TINYINT       NOT NULL DEFAULT 2      COMMENT '0=已结束, 1=进行中, 2=未开始',
    `created_at`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_coupon_id` (`coupon_id`),
    INDEX `idx_status_time` (`status`, `start_time`, `end_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀券表';

-- ==================== 用户优惠券表（不变） ====================
CREATE TABLE IF NOT EXISTS `user_coupon` (
    `id`          BIGINT       AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    `user_id`     BIGINT       NOT NULL                COMMENT '用户 ID',
    `coupon_id`   BIGINT       NOT NULL                COMMENT '优惠券 ID（关联 coupon 表）',
    `status`      TINYINT      NOT NULL DEFAULT 0      COMMENT '0=未使用, 1=已使用, 2=已过期',
    `code`        VARCHAR(32)  NOT NULL                COMMENT '核销码',
    `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `used_at`     DATETIME     DEFAULT NULL            COMMENT '使用时间',
    `updated_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_user_id` (`user_id`),
    UNIQUE INDEX `uk_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户优惠券表';

-- ==================== 秒杀订单表 ====================
CREATE TABLE IF NOT EXISTS `seckill_order` (
    `id`                BIGINT        NOT NULL PRIMARY KEY COMMENT '主键（MP 雪花算法生成）',
    `coupon_id`         BIGINT        NOT NULL                COMMENT '优惠券 ID',
    `seckill_coupon_id` BIGINT        NOT NULL                COMMENT '秒杀券 ID',
    `user_id`           BIGINT        NOT NULL                COMMENT '用户 ID',
    `seckill_price`     DECIMAL(10,2) NOT NULL                COMMENT '秒杀价格',
    `status`            TINYINT       NOT NULL DEFAULT 0      COMMENT '0=待支付, 1=已支付, 2=已取消, 3=已退款',
    `created_at`        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_coupon_id` (`coupon_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀订单表';
