-- ==================== 分类表 ====================
CREATE TABLE IF NOT EXISTS `category` (
    `id`          BIGINT        AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    `name`        VARCHAR(50)   NOT NULL                COMMENT '分类名称（美食/酒店/娱乐...）',
    `icon`        VARCHAR(500)  DEFAULT NULL            COMMENT '分类图标 URL',
    `sort_order`  INT           NOT NULL DEFAULT 0      COMMENT '排序值，越小越靠前',
    `created_at`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='分类表';

-- ==================== 商家表 ====================
CREATE TABLE IF NOT EXISTS `merchant` (
    `id`              BIGINT        AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    `name`            VARCHAR(100)  NOT NULL                COMMENT '商家名称',
    `category_id`     BIGINT        NOT NULL                COMMENT '所属分类 ID',
    `address`         VARCHAR(300)  NOT NULL                COMMENT '地址',
    `phone`           VARCHAR(20)   NOT NULL                COMMENT '联系电话',
    `opening_time`    TIME          DEFAULT NULL            COMMENT '营业开始时间',
    `closing_time`    TIME          DEFAULT NULL            COMMENT '营业结束时间',
    `description`     TEXT          DEFAULT NULL            COMMENT '商家简介',
    `cover_image`     VARCHAR(500)  DEFAULT NULL            COMMENT '封面图片 URL',
    `images`          VARCHAR(2000) DEFAULT NULL            COMMENT '相册图片，JSON 数组',
    `latitude`        DECIMAL(10,7) NOT NULL                COMMENT '纬度',
    `longitude`       DECIMAL(10,7) NOT NULL                COMMENT '经度',
    `user_id`         BIGINT        NOT NULL                COMMENT '所属用户（商家身份）',
    `status`          TINYINT       NOT NULL DEFAULT 0      COMMENT '0=待审核, 1=已通过, 2=已拒绝',
    `created_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_category_id` (`category_id`),
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商家表';

-- ==================== 默认分类数据 ====================
INSERT INTO `category` (`name`, `sort_order`) VALUES
('美食', 1),
('酒店', 2),
('休闲娱乐', 3),
('购物', 4),
('生活服务', 5),
('运动健身', 6),
('教育培训', 7),
('医疗健康', 8);
