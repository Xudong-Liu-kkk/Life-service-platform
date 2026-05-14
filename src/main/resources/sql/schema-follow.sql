CREATE TABLE IF NOT EXISTS `follow` (
    `id`          BIGINT   AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    `follower_id` BIGINT   NOT NULL COMMENT '关注者 ID',
    `followee_id` BIGINT   NOT NULL COMMENT '被关注者 ID',
    `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE INDEX `uk_follow` (`follower_id`, `followee_id`),
    INDEX `idx_follower` (`follower_id`),
    INDEX `idx_followee` (`followee_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='关注表';
