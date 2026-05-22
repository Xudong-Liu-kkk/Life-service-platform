package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.SeckillCoupon;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface SeckillCouponMapper extends BaseMapper<SeckillCoupon> {

    /**
     * MQ 消费订单时扣减 MySQL 最终库存。
     * 条件里带 remaining_qty > 0，防止 Redis/MQ 异常重放导致数据库库存扣成负数。
     */
    @Update("""
            UPDATE seckill_coupon
            SET remaining_qty = remaining_qty - 1
            WHERE id = #{id}
              AND remaining_qty > 0
            """)
    int decrementRemainingQty(@Param("id") Long id);

    /**
     * 待支付订单超时取消时回补 MySQL 最终库存。
     * total_qty 是上限，避免重复超时消息把库存加爆。
     */
    @Update("""
            UPDATE seckill_coupon
            SET remaining_qty = remaining_qty + 1
            WHERE id = #{id}
              AND remaining_qty < total_qty
            """)
    int incrementRemainingQty(@Param("id") Long id);
}
