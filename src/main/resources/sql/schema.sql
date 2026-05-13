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
