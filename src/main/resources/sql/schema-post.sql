-- ==================== 笔记表 ====================
CREATE TABLE IF NOT EXISTS `post` (
    `id`           BIGINT        AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    `user_id`      BIGINT        NOT NULL                COMMENT '作者 ID',
    `merchant_id`  BIGINT        DEFAULT NULL            COMMENT '关联商家（可选）',
    `title`        VARCHAR(200)  NOT NULL                COMMENT '笔记标题',
    `content`      TEXT          NOT NULL                COMMENT '正文',
    `cover_image`  VARCHAR(500)  DEFAULT NULL            COMMENT '封面图 URL',
    `images`       VARCHAR(3000) DEFAULT NULL            COMMENT '图片列表，JSON 数组',
    `view_count`   INT           NOT NULL DEFAULT 0      COMMENT '浏览量',
    `like_count`   INT           NOT NULL DEFAULT 0      COMMENT '点赞数',
    `status`       TINYINT       NOT NULL DEFAULT 1      COMMENT '0=草稿, 1=已发布',
    `created_at`   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_created_at` (`created_at`),
    INDEX `idx_like_count` (`like_count`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='笔记/探店贴表';

-- ==================== 点赞表 ====================
CREATE TABLE IF NOT EXISTS `post_like` (
    `id`         BIGINT   AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    `user_id`    BIGINT   NOT NULL COMMENT '用户 ID',
    `post_id`    BIGINT   NOT NULL COMMENT '笔记 ID',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE INDEX `uk_user_post` (`user_id`, `post_id`),
    INDEX `idx_post_id` (`post_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='笔记点赞表';
