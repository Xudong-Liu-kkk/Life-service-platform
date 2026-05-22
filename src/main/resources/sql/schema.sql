-- ==================== 用户表 ====================
CREATE TABLE IF NOT EXISTS `user` (
    `id`          BIGINT        AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    `username`    VARCHAR(50)   NOT NULL                COMMENT '用户名',
    `password`    VARCHAR(255)  NOT NULL                COMMENT '密码（BCrypt 加密）',
    `phone`       VARCHAR(20)   NOT NULL                COMMENT '手机号',
    `avatar`      VARCHAR(500)  DEFAULT NULL            COMMENT '头像 URL',
    `role`        TINYINT       NOT NULL DEFAULT 0      COMMENT '0=普通用户, 1=商家, 2=管理员',
    `status`      TINYINT       NOT NULL DEFAULT 0      COMMENT '0=正常, 1=禁用',
    `created_at`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE INDEX `uk_phone` (`phone`),
    UNIQUE INDEX `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- ==================== 钱包表 ====================
CREATE TABLE IF NOT EXISTS `wallet` (
    `id`          BIGINT        AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    `user_id`     BIGINT        NOT NULL                COMMENT '用户 ID',
    `balance`     DECIMAL(10,2) NOT NULL DEFAULT 0.00   COMMENT '钱包余额',
    `created_at`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE INDEX `uk_wallet_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户钱包表';

-- ==================== 钱包流水表 ====================
CREATE TABLE IF NOT EXISTS `wallet_transaction` (
    `id`            BIGINT        AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    `wallet_id`     BIGINT        NOT NULL                COMMENT '钱包 ID',
    `user_id`       BIGINT        NOT NULL                COMMENT '用户 ID',
    `type`          TINYINT       NOT NULL                COMMENT '1=充值, 2=支付, 3=退款',
    `amount`        DECIMAL(10,2) NOT NULL                COMMENT '交易金额',
    `balance_after` DECIMAL(10,2) NOT NULL                COMMENT '交易后余额',
    `order_id`      BIGINT        DEFAULT NULL            COMMENT '关联订单 ID',
    `remark`        VARCHAR(200)  DEFAULT NULL            COMMENT '备注',
    `created_at`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_wallet_user` (`user_id`),
    INDEX `idx_wallet_order` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='钱包流水表';

-- ==================== 团购套餐表 ====================
CREATE TABLE IF NOT EXISTS `group_package` (
    `id`             BIGINT        AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    `merchant_id`    BIGINT        NOT NULL                COMMENT '所属商家 ID',
    `title`          VARCHAR(100)  NOT NULL                COMMENT '套餐名称',
    `content`        TEXT          NOT NULL                COMMENT '套餐内容',
    `original_price` DECIMAL(10,2) NOT NULL                COMMENT '原价',
    `sale_price`     DECIMAL(10,2) NOT NULL                COMMENT '团购价',
    `stock`          INT           NOT NULL DEFAULT 0      COMMENT '剩余库存',
    `sold_count`     INT           NOT NULL DEFAULT 0      COMMENT '已售数量',
    `start_time`     DATETIME      NOT NULL                COMMENT '开始时间',
    `end_time`       DATETIME      NOT NULL                COMMENT '结束时间',
    `status`         TINYINT       NOT NULL DEFAULT 1      COMMENT '0=下架, 1=上架',
    `created_at`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_group_package_merchant` (`merchant_id`),
    INDEX `idx_group_package_status_time` (`status`, `end_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='团购套餐表';

-- ==================== 团购套餐订单表 ====================
CREATE TABLE IF NOT EXISTS `group_package_order` (
    `id`              BIGINT        NOT NULL PRIMARY KEY COMMENT '主键（雪花 ID）',
    `package_id`      BIGINT        NOT NULL                COMMENT '套餐 ID',
    `merchant_id`     BIGINT        NOT NULL                COMMENT '商家 ID',
    `user_id`         BIGINT        NOT NULL                COMMENT '用户 ID',
    `user_coupon_id`  BIGINT        DEFAULT NULL            COMMENT '使用的用户优惠券 ID',
    `package_amount`  DECIMAL(10,2) NOT NULL                COMMENT '套餐金额',
    `discount_amount` DECIMAL(10,2) NOT NULL DEFAULT 0.00   COMMENT '优惠金额',
    `pay_amount`      DECIMAL(10,2) NOT NULL                COMMENT '实付金额',
    `status`          TINYINT       NOT NULL DEFAULT 0      COMMENT '0=待支付, 1=已支付, 2=已取消, 3=已退款',
    `created_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_group_order_user` (`user_id`),
    INDEX `idx_group_order_package` (`package_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='团购套餐订单表';
