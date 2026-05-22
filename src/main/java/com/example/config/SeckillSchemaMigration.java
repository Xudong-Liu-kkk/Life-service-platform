package com.example.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;

/**
 * 开发环境轻量表结构迁移。
 * <p>
 * 项目没有引入 Flyway/Liquibase，旧 MySQL 表不会因为 CREATE TABLE IF NOT EXISTS 自动新增列。
 * 这里专门补齐秒杀剩余库存列，保证本地已有库也能直接启动和压测。
 * </p>
 */
@Slf4j
@Component
@Profile("dev")
public class SeckillSchemaMigration {

    private final JdbcTemplate jdbcTemplate;

    public SeckillSchemaMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @PostConstruct
    public void migrate() {
        if (!tableExists("seckill_coupon") || columnExists("seckill_coupon", "remaining_qty")) {
            return;
        }

        jdbcTemplate.execute("""
                ALTER TABLE seckill_coupon
                ADD COLUMN remaining_qty INT NULL COMMENT 'MySQL 最终态剩余库存' AFTER total_qty
                """);
        jdbcTemplate.execute("""
                UPDATE seckill_coupon sc
                LEFT JOIN (
                    SELECT seckill_coupon_id, COUNT(*) AS sold_count
                    FROM seckill_order
                    WHERE status IN (0, 1)
                    GROUP BY seckill_coupon_id
                ) so ON so.seckill_coupon_id = sc.id
                SET sc.remaining_qty = GREATEST(sc.total_qty - COALESCE(so.sold_count, 0), 0)
                """);
        jdbcTemplate.execute("""
                ALTER TABLE seckill_coupon
                MODIFY remaining_qty INT NOT NULL COMMENT 'MySQL 最终态剩余库存'
                """);
        log.info("已补齐 seckill_coupon.remaining_qty，并按现有秒杀订单回填剩余库存");
    }

    private boolean tableExists(String tableName) {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM information_schema.tables
                WHERE table_schema = DATABASE()
                  AND table_name = ?
                """, Integer.class, tableName);
        return count != null && count > 0;
    }

    private boolean columnExists(String tableName, String columnName) {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM information_schema.columns
                WHERE table_schema = DATABASE()
                  AND table_name = ?
                  AND column_name = ?
                """, Integer.class, tableName, columnName);
        return count != null && count > 0;
    }
}
