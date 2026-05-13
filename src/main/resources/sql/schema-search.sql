-- ==================== 搜索关键词表 ====================
CREATE TABLE IF NOT EXISTS `search_keyword` (
    `id`           BIGINT       AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    `keyword`      VARCHAR(50)  NOT NULL                COMMENT '搜索关键词',
    `search_count` INT          NOT NULL DEFAULT 0      COMMENT '搜索次数',
    `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE INDEX `uk_keyword` (`keyword`),
    INDEX `idx_search_count` (`search_count`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='搜索关键词表';

-- ==================== 初始热搜词 ====================
INSERT INTO `search_keyword` (`keyword`, `search_count`) VALUES
('火锅', 128),
('川菜', 96),
('奶茶', 85),
('烧烤', 72),
('咖啡', 58),
('日料', 45),
('蛋糕', 32),
('火锅店', 28);
