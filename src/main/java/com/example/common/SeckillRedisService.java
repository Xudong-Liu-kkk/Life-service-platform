package com.example.common;

import com.example.entity.SeckillCoupon;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 秒杀券 Redis 服务 —— 库存预热、信息缓存、Lua 原子抢购
 * <p>
 * Key 设计：<br>
 * seckill:stock:{couponId}       → INT    剩余库存<br>
 * seckill:info:{couponId}        → HASH   秒杀详情<br>
 * seckill:users:{couponId}       → SET    已抢用户 ID 集合
 * </p>
 */
@Profile("!test")
@Component
public class SeckillRedisService {

    private static final String STOCK_PREFIX = "seckill:stock:";
    private static final String INFO_PREFIX  = "seckill:info:";
    private static final String USERS_PREFIX = "seckill:users:";

    @Autowired
    private StringRedisTemplate redisTemplate;

    /** Lua 脚本 —— seckill.lua，加载到内存执行 */
    private final DefaultRedisScript<Long> seckillScript = new DefaultRedisScript<>();

    @PostConstruct
    public void initScript() {
        seckillScript.setLocation(new ClassPathResource("seckill.lua"));
        seckillScript.setResultType(Long.class);
    }

    // ==================== Lua 原子抢购 ====================

    /**
     * 执行秒杀 Lua 脚本
     *
     * @param couponId 优惠券 ID
     * @param userId   用户 ID
     * @return 0=抢购成功, 1=库存不足, 2=重复抢购
     */
    public long executeSeckill(Long couponId, Long userId) {
        return redisTemplate.execute(
                seckillScript,
                List.of(),  // 无 KEYS，全部用 ARGV 传参
                String.valueOf(couponId),
                String.valueOf(userId)
        );
    }

    // ==================== 库存预热 / 清理 ====================

    /** 秒杀券创建时：库存写入 Redis */
    public void initStock(Long couponId, int totalQty) {
        redisTemplate.opsForValue().set(STOCK_PREFIX + couponId, String.valueOf(totalQty));
    }

    /** 获取剩余库存 */
    public int getStock(Long couponId) {
        String val = redisTemplate.opsForValue().get(STOCK_PREFIX + couponId);
        return val != null ? Integer.parseInt(val) : -1;
    }

    /** 释放库存：订单超时取消后把名额放回 Redis */
    public void releaseStock(Long couponId) {
        redisTemplate.opsForValue().increment(STOCK_PREFIX + couponId);
    }

    /** 释放用户抢购标记：允许用户在秒杀未结束时重新抢 */
    public void releaseUser(Long couponId, Long userId) {
        redisTemplate.opsForSet().remove(USERS_PREFIX + couponId, String.valueOf(userId));
    }

    /** 秒杀券删除/结束时：清理库存 key */
    public void clearStock(Long couponId) {
        redisTemplate.delete(STOCK_PREFIX + couponId);
    }

    // ==================== 秒杀信息缓存 ====================

    /** 秒杀券创建时：详情写入 Redis Hash */
    public void initInfo(Long couponId, SeckillCoupon seckill) {
        String key = INFO_PREFIX + couponId;
        Map<String, String> fields = Map.of(
                "seckillId", String.valueOf(seckill.getId()),
                "seckillPrice", seckill.getSeckillPrice().toString(),
                "totalQty", String.valueOf(seckill.getTotalQty()),
                "remainingQty", String.valueOf(seckill.getRemainingQty() == null ? seckill.getTotalQty() : seckill.getRemainingQty()),
                "startTime", format(seckill.getStartTime()),
                "endTime", format(seckill.getEndTime()),
                "status", String.valueOf(seckill.getStatus())
        );
        redisTemplate.opsForHash().putAll(key, fields);
    }

    /** 获取秒杀详情 Hash */
    public Map<Object, Object> getInfo(Long couponId) {
        return redisTemplate.opsForHash().entries(INFO_PREFIX + couponId);
    }

    /** 清理秒杀信息 */
    public void clearInfo(Long couponId) {
        redisTemplate.delete(INFO_PREFIX + couponId);
    }

    // ==================== 全部清除 ====================

    /** 清除该秒杀券的所有 Redis 数据 */
    public void clearAll(Long couponId) {
        redisTemplate.delete(STOCK_PREFIX + couponId);
        redisTemplate.delete(INFO_PREFIX + couponId);
        redisTemplate.delete(USERS_PREFIX + couponId);
    }

    private String format(LocalDateTime dt) {
        return dt != null ? dt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) : "";
    }
}
