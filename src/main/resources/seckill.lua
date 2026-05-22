-- ==================== 秒杀资格校验 Lua 脚本 ====================
-- 在 Redis 中原子执行：库存校验 → 重复校验 → 扣库存 → 标记用户
-- 返回值：0=抢购成功, 1=库存不足, 2=重复抢购
--
-- 参数 ARGV[1] = couponId, ARGV[2] = userId

local couponId = ARGV[1]
local userId = ARGV[2]

-- 库存 key
local stockKey = 'seckill:stock:' .. couponId
-- 已抢用户集合 key
local usersKey = 'seckill:users:' .. couponId

-- 1. 库存校验（get 返回 nil 时也要拦截，防止库存变负数）
local stock = tonumber(redis.call('get', stockKey))
if stock == nil or stock <= 0 then
    return 1
end

---- 2. 重复下单校验
--if redis.call('sismember', usersKey, userId) == 1 then
--    return 2
--end

-- 3. 原子扣库存 + 记录用户
redis.call('incrby', stockKey, -1)
redis.call('sadd', usersKey, userId)
return 0
