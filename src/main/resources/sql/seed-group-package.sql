-- 给现有已通过商家补充团购套餐数据。
-- 可重复执行：同一商家的同名套餐已存在时不会重复插入。

SET NAMES utf8mb4;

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

INSERT INTO `group_package`
(`merchant_id`, `title`, `content`, `original_price`, `sale_price`, `stock`, `sold_count`, `start_time`, `end_time`, `status`)
SELECT m.id, '双人精选套餐', '招牌主食2份，小食2份，饮品2杯；周一至周日可用，节假日通用。', 158.00, 99.00, 80, 18, NOW(), DATE_ADD(NOW(), INTERVAL 60 DAY), 1
FROM merchant m
WHERE m.status = 1 AND m.category_id = 1
  AND NOT EXISTS (SELECT 1 FROM group_package gp WHERE gp.merchant_id = m.id AND gp.title = '双人精选套餐');

INSERT INTO `group_package`
(`merchant_id`, `title`, `content`, `original_price`, `sale_price`, `stock`, `sold_count`, `start_time`, `end_time`, `status`)
SELECT m.id, '家庭分享套餐', '3-4人分享装，含招牌菜/小吃/饮品组合；到店核销使用。', 268.00, 188.00, 50, 12, NOW(), DATE_ADD(NOW(), INTERVAL 60 DAY), 1
FROM merchant m
WHERE m.status = 1 AND m.category_id = 1
  AND NOT EXISTS (SELECT 1 FROM group_package gp WHERE gp.merchant_id = m.id AND gp.title = '家庭分享套餐');

INSERT INTO `group_package`
(`merchant_id`, `title`, `content`, `original_price`, `sale_price`, `stock`, `sold_count`, `start_time`, `end_time`, `status`)
SELECT m.id, '舒适大床房1晚', '大床房住宿1晚，含双早；需提前预约，周末可用。', 699.00, 399.00, 40, 9, NOW(), DATE_ADD(NOW(), INTERVAL 90 DAY), 1
FROM merchant m
WHERE m.status = 1 AND m.category_id = 2
  AND NOT EXISTS (SELECT 1 FROM group_package gp WHERE gp.merchant_id = m.id AND gp.title = '舒适大床房1晚');

INSERT INTO `group_package`
(`merchant_id`, `title`, `content`, `original_price`, `sale_price`, `stock`, `sold_count`, `start_time`, `end_time`, `status`)
SELECT m.id, '双人下午茶/自助早餐', '双人餐饮套餐，含饮品和甜点/早餐；按门店规则预约使用。', 258.00, 168.00, 60, 15, NOW(), DATE_ADD(NOW(), INTERVAL 90 DAY), 1
FROM merchant m
WHERE m.status = 1 AND m.category_id = 2
  AND NOT EXISTS (SELECT 1 FROM group_package gp WHERE gp.merchant_id = m.id AND gp.title = '双人下午茶/自助早餐');

INSERT INTO `group_package`
(`merchant_id`, `title`, `content`, `original_price`, `sale_price`, `stock`, `sold_count`, `start_time`, `end_time`, `status`)
SELECT m.id, '双人娱乐体验套餐', '双人娱乐体验，含基础项目和饮品；到店核销使用。', 198.00, 129.00, 70, 21, NOW(), DATE_ADD(NOW(), INTERVAL 60 DAY), 1
FROM merchant m
WHERE m.status = 1 AND m.category_id = 3
  AND NOT EXISTS (SELECT 1 FROM group_package gp WHERE gp.merchant_id = m.id AND gp.title = '双人娱乐体验套餐');

INSERT INTO `group_package`
(`merchant_id`, `title`, `content`, `original_price`, `sale_price`, `stock`, `sold_count`, `start_time`, `end_time`, `status`)
SELECT m.id, '四人畅玩套餐', '4人同行套餐，含时段权益/项目体验；高峰期建议提前预约。', 368.00, 238.00, 45, 10, NOW(), DATE_ADD(NOW(), INTERVAL 60 DAY), 1
FROM merchant m
WHERE m.status = 1 AND m.category_id = 3
  AND NOT EXISTS (SELECT 1 FROM group_package gp WHERE gp.merchant_id = m.id AND gp.title = '四人畅玩套餐');

INSERT INTO `group_package`
(`merchant_id`, `title`, `content`, `original_price`, `sale_price`, `stock`, `sold_count`, `start_time`, `end_time`, `status`)
SELECT m.id, '购物代金套餐', '实付抵扣门店消费，部分专柜除外；到店按规则使用。', 300.00, 258.00, 100, 26, NOW(), DATE_ADD(NOW(), INTERVAL 60 DAY), 1
FROM merchant m
WHERE m.status = 1 AND m.category_id = 4
  AND NOT EXISTS (SELECT 1 FROM group_package gp WHERE gp.merchant_id = m.id AND gp.title = '购物代金套餐');

INSERT INTO `group_package`
(`merchant_id`, `title`, `content`, `original_price`, `sale_price`, `stock`, `sold_count`, `start_time`, `end_time`, `status`)
SELECT m.id, '会员体验套餐', '会员权益体验，含指定折扣/积分权益；以门店说明为准。', 199.00, 99.00, 80, 17, NOW(), DATE_ADD(NOW(), INTERVAL 60 DAY), 1
FROM merchant m
WHERE m.status = 1 AND m.category_id = 4
  AND NOT EXISTS (SELECT 1 FROM group_package gp WHERE gp.merchant_id = m.id AND gp.title = '会员体验套餐');

INSERT INTO `group_package`
(`merchant_id`, `title`, `content`, `original_price`, `sale_price`, `stock`, `sold_count`, `start_time`, `end_time`, `status`)
SELECT m.id, '生活服务体验套餐', '基础服务1次，含咨询/护理/检测等；到店核销使用。', 128.00, 79.00, 70, 14, NOW(), DATE_ADD(NOW(), INTERVAL 60 DAY), 1
FROM merchant m
WHERE m.status = 1 AND m.category_id = 5
  AND NOT EXISTS (SELECT 1 FROM group_package gp WHERE gp.merchant_id = m.id AND gp.title = '生活服务体验套餐');

INSERT INTO `group_package`
(`merchant_id`, `title`, `content`, `original_price`, `sale_price`, `stock`, `sold_count`, `start_time`, `end_time`, `status`)
SELECT m.id, '精致护理套餐', '精选服务项目1次，含专业护理和基础用品；需提前预约。', 268.00, 168.00, 45, 8, NOW(), DATE_ADD(NOW(), INTERVAL 60 DAY), 1
FROM merchant m
WHERE m.status = 1 AND m.category_id = 5
  AND NOT EXISTS (SELECT 1 FROM group_package gp WHERE gp.merchant_id = m.id AND gp.title = '精致护理套餐');

INSERT INTO `group_package`
(`merchant_id`, `title`, `content`, `original_price`, `sale_price`, `stock`, `sold_count`, `start_time`, `end_time`, `status`)
SELECT m.id, '单次训练体验', '健身/团课体验1次，含基础测评；新老用户均可购买。', 99.00, 39.00, 120, 33, NOW(), DATE_ADD(NOW(), INTERVAL 60 DAY), 1
FROM merchant m
WHERE m.status = 1 AND m.category_id = 6
  AND NOT EXISTS (SELECT 1 FROM group_package gp WHERE gp.merchant_id = m.id AND gp.title = '单次训练体验');

INSERT INTO `group_package`
(`merchant_id`, `title`, `content`, `original_price`, `sale_price`, `stock`, `sold_count`, `start_time`, `end_time`, `status`)
SELECT m.id, '月卡体验套餐', '30天训练权益，含基础器械/团课体验；以门店开放项目为准。', 399.00, 199.00, 50, 11, NOW(), DATE_ADD(NOW(), INTERVAL 60 DAY), 1
FROM merchant m
WHERE m.status = 1 AND m.category_id = 6
  AND NOT EXISTS (SELECT 1 FROM group_package gp WHERE gp.merchant_id = m.id AND gp.title = '月卡体验套餐');

INSERT INTO `group_package`
(`merchant_id`, `title`, `content`, `original_price`, `sale_price`, `stock`, `sold_count`, `start_time`, `end_time`, `status`)
SELECT m.id, '试听体验课', '1对1/小班试听课1节，含学习规划建议；需预约。', 199.00, 49.00, 100, 24, NOW(), DATE_ADD(NOW(), INTERVAL 60 DAY), 1
FROM merchant m
WHERE m.status = 1 AND m.category_id = 7
  AND NOT EXISTS (SELECT 1 FROM group_package gp WHERE gp.merchant_id = m.id AND gp.title = '试听体验课');

INSERT INTO `group_package`
(`merchant_id`, `title`, `content`, `original_price`, `sale_price`, `stock`, `sold_count`, `start_time`, `end_time`, `status`)
SELECT m.id, '能力测评套餐', '专业能力测评1次，含测评报告和课程建议。', 299.00, 99.00, 70, 16, NOW(), DATE_ADD(NOW(), INTERVAL 60 DAY), 1
FROM merchant m
WHERE m.status = 1 AND m.category_id = 7
  AND NOT EXISTS (SELECT 1 FROM group_package gp WHERE gp.merchant_id = m.id AND gp.title = '能力测评套餐');

INSERT INTO `group_package`
(`merchant_id`, `title`, `content`, `original_price`, `sale_price`, `stock`, `sold_count`, `start_time`, `end_time`, `status`)
SELECT m.id, '基础健康检查', '基础项目检查1次，含报告解读；需提前预约。', 399.00, 199.00, 80, 19, NOW(), DATE_ADD(NOW(), INTERVAL 90 DAY), 1
FROM merchant m
WHERE m.status = 1 AND m.category_id = 8
  AND NOT EXISTS (SELECT 1 FROM group_package gp WHERE gp.merchant_id = m.id AND gp.title = '基础健康检查');

INSERT INTO `group_package`
(`merchant_id`, `title`, `content`, `original_price`, `sale_price`, `stock`, `sold_count`, `start_time`, `end_time`, `status`)
SELECT m.id, '安心护理套餐', '专项护理/检查服务1次，含专业建议；到店核销使用。', 699.00, 399.00, 45, 7, NOW(), DATE_ADD(NOW(), INTERVAL 90 DAY), 1
FROM merchant m
WHERE m.status = 1 AND m.category_id = 8
  AND NOT EXISTS (SELECT 1 FROM group_package gp WHERE gp.merchant_id = m.id AND gp.title = '安心护理套餐');
