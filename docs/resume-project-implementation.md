# 本地生活服务平台简历亮点实现说明

本文对应简历中的六个核心亮点，用来说明每个能力的设计目的、完整执行链路和主要代码入口。整体项目基于 Spring Boot、MyBatis-Plus、MySQL、Redis、Caffeine、RabbitMQ、Elasticsearch、Canal、Sentinel 实现。

## 1. 商户搜索服务优化

### 简历表述

基于 Elasticsearch + IK 分词器构建商户搜索索引，支持商户名称模糊检索与自动补全搜索建议；在 ES 文档中冗余封面图、评分、营业时间等字段，搜索结果页直接返回商户卡片数据，避免搜索后再次回表 MySQL，降低接口响应延迟。

### 实现目标

商户搜索是典型的读多场景，如果直接使用 MySQL `LIKE` 做模糊查询，数据量上来后查询性能和相关性都比较弱。因此项目把商户搜索从普通列表接口中拆出来，统一由搜索接口负责，并使用 Elasticsearch 保存一份面向搜索页展示的商户文档。

ES 文档中不是只保存商户名称，而是冗余了搜索结果页所需的卡片字段，例如封面图、分类名、地址、经纬度、营业时间、平均评分、评价数等。这样搜索接口拿到 ES 结果后即可直接组装前端卡片，减少“先搜 ID，再回表查商户详情”的链路。

### 查询链路

1. 前端调用 `/api/search/all` 或 `/api/search/merchant-suggestions`。
2. `SearchController` 接收关键词、分页、分类、排序、经纬度等参数。
3. `SearchServiceImpl` 对关键词、分页大小、排序方式进行标准化。
4. 如果启用了 ES，优先通过 `MerchantSearchRepository` 查询 `life_merchant` 索引。
5. ES 不可用、索引未初始化或查询异常时，降级到 MySQL `merchant` 表的名称模糊查询。
6. 搜索结果统一转换成前端卡片结构，返回商户、笔记、用户等搜索结果。

### 索引设计

代码入口：`ElasticsearchMerchantSearchRepository`

`life_merchant` 索引中的核心字段：

- `name`：商户名称，使用 `ik_max_word` 建索引、`ik_smart` 查询。
- `categoryId`、`categoryName`：分类过滤和展示。
- `address`、`coverImage`：结果卡片展示字段。
- `latitude`、`longitude`：用于搜索结果按距离补充排序。
- `businessHours`：营业时间展示。
- `avgRating`、`reviewCount`：评分排序和展示。
- `createdAt`：用于最新排序。

查询时使用 `match_phrase_prefix` + `match` 匹配商户名称，并使用 `status=1` 过滤有效商户。返回结果时使用高亮字段 `highlightTitle` 增强前端展示。

### 索引同步链路

代码入口：`MerchantSearchIndexService`

商户索引维护不放在搜索接口里，而是由同步链路触发：

1. 商户创建、修改、审核、评价变化或分类变化后产生商户变更事件。
2. 消费端回表查询商户最新数据。
3. `MerchantSearchIndexService.toDocument` 把数据库商户转换成 ES 文档。
4. 有效商户写入 ES，失效或删除商户从 ES 删除。

这样搜索索引是业务数据的只读投影，主数据仍以 MySQL 为准。

### 主要代码入口

- `src/main/java/com/example/controller/SearchController.java`
- `src/main/java/com/example/service/impl/SearchServiceImpl.java`
- `src/main/java/com/example/search/ElasticsearchMerchantSearchRepository.java`
- `src/main/java/com/example/search/MerchantSearchIndexService.java`
- `src/main/java/com/example/search/MerchantSearchDocument.java`

## 2. 商户缓存体系设计

### 简历表述

针对商户详情、分类列表等高频访问场景设计 Caffeine + Redis 多级缓存体系；详情缓存结合空值缓存、逻辑过期与互斥锁解决缓存穿透、热点 Key 重建和缓存击穿问题；列表缓存基于分类维度 version + queryHash 构建分页缓存 Key，通过版本号命名空间实现分类级快速失效，避免 Redis 扫描删除大量 Key，并结合本地缓存降低热点查询延迟与数据库压力。

### 详情缓存链路

代码入口：`MerchantDetailCacheServiceImpl`、`MerchantServiceImpl.getDetail`

商户详情缓存用于回答“某个商户完整信息是什么”。它缓存的是 `MerchantVO`，包含商户基本信息、分类名、评分、评价数、营业时间、图片、经纬度等详情页需要的数据。

读取流程：

1. `MerchantServiceImpl.getDetail(id)` 调用 `merchantDetailCacheService.getOrLoad(id, loader)`。
2. 先查 Caffeine 本地缓存。
3. 本地缓存未命中后查 Redis：`cache:merchant:detail:{merchantId}`。
4. Redis 命中未逻辑过期数据，则反序列化成 `MerchantVO`，写回 Caffeine 后返回。
5. Redis 命中空字符串，表示空值缓存，直接返回“商户不存在”。
6. Redis 命中但已逻辑过期时，当前线程仍返回旧数据；如果抢到互斥锁，则提交后台线程异步查询 MySQL 并刷新 Redis 和 Caffeine。
7. Redis 未命中时进入互斥锁兜底流程，只有拿到锁的线程回源查询 MySQL。
8. 没拿到锁的线程短暂重试读取缓存，避免大量请求同时打到数据库。
9. MySQL 查到商户后构建 `MerchantVO`，写入 Caffeine 和 Redis。
10. MySQL 查不到时写入短 TTL 空值缓存，避免非法 ID 持续打到数据库。

详情缓存的关键点：

- Caffeine 本地缓存保留 30 秒，用来挡住短时间内的热点商户详情请求。
- Redis 正常值采用“物理 TTL + 逻辑过期时间”结构，逻辑过期时间为 30 分钟左右并追加随机分钟数，物理 TTL 更长，用于保留可返回的旧值。
- 逻辑过期命中时返回旧数据，并由后台线程异步重建缓存，避免热点 Key 过期瞬间阻塞用户请求。
- Redis 未命中时使用 `lock:merchant:detail:{merchantId}` 互斥锁保护回源，防止缓存击穿。
- 空值缓存 TTL 为 5 分钟，防止缓存穿透，同时避免不存在的数据被长期缓存。
- 商户更新或同步事件到达后同时删除本地缓存和 Redis 缓存。

### 列表缓存链路

代码入口：`MerchantListCacheServiceImpl`、`MerchantServiceImpl.list`

商户列表缓存用于回答“某个分类、某个排序条件下，第 N 页有哪些商户卡片”。它缓存的是分页快照 `PageSnapshot`，而不是 MyBatis-Plus 的 `Page` 对象本身，避免把框架对象结构暴露进 Redis。

读取流程：

1. 前端调用 `/api/merchant` 分类列表接口。
2. 如果是 `nearby` 且带有经纬度，则走 Redis GEO 附近查询，不进入列表缓存。
3. 如果是 `latest`、`rating`、`popular` 等低维度列表，则构建列表缓存查询对象。
4. `MerchantListCacheServiceImpl` 根据分类 ID、版本号和 queryHash 构建 Key。
5. 先查 Caffeine 本地列表缓存。
6. 本地缓存未命中后查 Redis 列表快照。
7. Redis 命中则反序列化为 `PageSnapshot`，转换回 `Page<MerchantVO>`。
8. Redis 未命中才查询 MySQL，并把结果写入本地缓存和 Redis。

当前列表缓存 Key 结构：

```text
cache:merchant:list:cat:{categoryId}:v:{version}:{queryHash}
cache:merchant:list:version:cat:{categoryId}
```

`queryHash` 来源于标准化后的查询条件：

```text
page | size | categoryId | sortBy
```

为什么不把经纬度放进 queryHash：

用户坐标几乎是无限维度，如果把 `lat/lng/radiusKm` 放入列表缓存 Key，会导致 Key 数量膨胀、命中率下降。因此项目把附近排序单独交给 Redis GEO 做候选商户召回，列表缓存只缓存分类榜单、评分榜单、最新榜单这种低维查询。

### 分类级版本号失效

商户列表缓存没有通过扫描 Redis 删除旧 Key，而是使用分类维度版本号：

1. 每个分类有一个版本号 Key：`cache:merchant:list:version:cat:{categoryId}`。
2. 当前版本号参与列表缓存 Key 生成。
3. 某个商户发生变更时，先查出它所属分类。
4. 只递增该分类版本号。
5. 新请求会使用新版本号生成新 Key，旧 Key 不再被读到，等待 TTL 自然过期。

这样做的好处是失效成本稳定，不需要 `SCAN` 或批量删除大量 Redis Key，并且评价变化只影响对应商户所在分类，不会让所有分类列表一起失效。

### 主要代码入口

- `src/main/java/com/example/service/impl/MerchantServiceImpl.java`
- `src/main/java/com/example/service/impl/MerchantDetailCacheServiceImpl.java`
- `src/main/java/com/example/service/impl/MerchantListCacheServiceImpl.java`
- `src/main/java/com/example/service/domain/MerchantDetailCacheService.java`
- `src/main/java/com/example/service/domain/MerchantListCacheService.java`

## 3. 数据同步链路建设

### 简历表述

引入 Canal 监听 MySQL binlog，并通过 RabbitMQ 分发商户变更事件，异步刷新 Redis 商户缓存与 Elasticsearch 索引，实现缓存与搜索索引更新解耦，降低业务代码直接双写带来的维护成本与一致性风险。

### 实现目标

商户数据写入 MySQL 后，需要同步更新两类派生数据：

- Redis 商户详情缓存和列表缓存。
- Elasticsearch 商户搜索索引。

如果在每个业务写接口中直接双写 Redis 和 ES，代码会变得分散，而且一旦某次写 ES 失败，就容易出现主数据和索引不一致。项目采用 Canal + RabbitMQ，把 MySQL 变更转成异步同步事件，由统一消费者处理缓存失效和索引刷新。

### 完整链路

1. MySQL 开启 binlog，商户、评价、团购套餐、分类等表发生变更。
2. Canal Server 监听 MySQL binlog。
3. Spring Boot 中的 `CanalClientRunner` 连接 Canal Server，批量拉取 binlog 事件。
4. `MerchantBinlogRelay` 解析 binlog，提取受影响的 `merchantId`。
5. `MerchantSyncEventPublisherImpl` 把商户同步事件发送到 RabbitMQ。
6. RabbitMQ 路由到 `merchant.sync.queue`。
7. `MerchantSyncListener` 消费消息。
8. 消费者回表读取商户最新数据。
9. 更新或删除 ES 中的 `life_merchant` 文档。
10. 删除商户详情缓存。
11. 递增该商户所属分类的列表缓存版本号。

### 事件来源

`MerchantBinlogRelay` 当前处理的表：

- `merchant`：商户主体变化，直接提取商户 ID。
- `review`：评价变化会影响商户评分和评价数，提取 `merchant_id`。
- `group_package`：套餐变化可能影响商户详情页展示，提取 `merchant_id`。
- `category`：分类名变化后，需要同步该分类下所有商户。

### 为什么通过 MQ 解耦

Canal 负责感知数据库变化，RabbitMQ 负责削峰和异步分发。这样业务写接口不需要关心 ES 和 Redis 的具体更新逻辑，只要主数据写入 MySQL 成功，后续派生数据由同步消费者统一维护。

如果 ES 暂时不可用，业务主流程不会被阻塞；缓存也可以通过失效和回源恢复。这个设计牺牲的是短暂最终一致性，换来的是更低的业务耦合和更好的可维护性。

### 主要代码入口

- `src/main/java/com/example/canal/CanalClientRunner.java`
- `src/main/java/com/example/canal/MerchantBinlogRelay.java`
- `src/main/java/com/example/service/impl/MerchantSyncEventPublisherImpl.java`
- `src/main/java/com/example/listener/MerchantSyncListener.java`
- `src/main/java/com/example/config/RabbitMQConfig.java`
- `src/main/java/com/example/search/MerchantSearchIndexService.java`

## 4. 优惠券秒杀系统实现

### 简历表述

基于 Redis + Lua 脚本完成库存扣减与一人一单资格校验，并预减秒杀库存保证操作原子性；结合 Caffeine 本地缓存快速拦截已售罄商品请求，减少无效流量对 Redis 的访问；通过 RabbitMQ 异步创建秒杀订单削峰写入 MySQL，使用雪花算法生成全局唯一订单 ID，并通过数据库乐观锁进行最终库存校验，保证高并发场景下库存不超卖。

### 抢券入口链路

代码入口：`SeckillController.grab`、`SeckillServiceImpl.grab`

1. 前端请求 `POST /api/seckill/{couponId}/grab`。
2. `SeckillController` 通过 `@SentinelResource` 进入 Sentinel 保护资源 `seckill:grab`。
3. 服务层从 Redis Hash `seckill:info:{couponId}` 读取秒杀活动快照。
4. 校验活动状态、开始时间和结束时间。
5. 查询 Caffeine 本地售罄缓存，已售罄则直接返回，不访问 Redis。
6. 执行 Redis Lua 脚本。
7. Lua 在 Redis 内部原子完成库存检查、重复购买检查、扣减库存、记录用户。
8. 抢购成功后使用 MyBatis-Plus `IdWorker.getId()` 生成订单 ID。
9. 发送 `SeckillOrderMessage` 到 RabbitMQ。
10. 接口立即返回抢购成功和订单 ID。

### Redis Key 设计

代码入口：`SeckillRedisService`

```text
seckill:stock:{couponId}  -> 秒杀剩余库存
seckill:info:{couponId}   -> 秒杀活动信息 Hash
seckill:users:{couponId}  -> 已抢用户集合
```

`seckill:info:{couponId}` 保存活动快照，包括秒杀 ID、秒杀价、总库存、剩余库存、开始时间、结束时间、状态等。这样秒杀入口不需要先查询 MySQL 秒杀券信息。

### Lua 原子校验

代码入口：`src/main/resources/seckill.lua`

Lua 脚本的目标是把高并发下必须原子的逻辑放在 Redis 单线程内执行：

1. 读取库存。
2. 库存不存在或库存小于等于 0，返回库存不足。
3. 检查用户是否已经抢过。
4. 扣减库存。
5. 把用户 ID 加入已抢集合。
6. 返回抢购成功。

当前压测阶段代码中一人一单校验被临时注释，正式简历表述如果写“一人一单资格校验”，需要确保交付版本中恢复 `sismember` 判断。

### 异步订单落库链路

代码入口：`SeckillOrderListener.handleSeckillOrder`

1. 消费 `seckill.order.queue` 中的秒杀下单消息。
2. 先按 `orderId` 查询订单是否已存在，避免 MQ 重复投递导致重复创建。
3. 查询 `seckill_coupon` 秒杀券记录。
4. 执行 `seckillCouponMapper.decrementRemainingQty` 扣减 MySQL 剩余库存。
5. SQL 条件中带 `remaining_qty > 0`，作为数据库层最终兜底。
6. 扣减成功后插入 `seckill_order`，状态为 `PENDING`。
7. 发送订单超时消息到延迟队列，等待 TTL 后触发取消。

数据库库存扣减不是普通的先查再改，而是通过条件更新完成：

```sql
UPDATE seckill_coupon
SET remaining_qty = remaining_qty - 1
WHERE id = #{id}
  AND remaining_qty > 0
```

这相当于数据库层的乐观锁兜底，即使 Redis 或 MQ 出现异常重放，也不会把 MySQL 库存扣成负数。

### 本地售罄缓存

秒杀入口在 Redis 返回库存不足，或扣减后发现 Redis 库存已经为 0 时，会把该优惠券标记到 `SoldOutCache`。后续同一券的抢购请求可直接在本地拦截，减少无效请求访问 Redis。

超时取消回补库存时，会清理售罄标记，避免用户取消或订单超时后仍被本地缓存误判为售罄。

### 主要代码入口

- `src/main/java/com/example/controller/SeckillController.java`
- `src/main/java/com/example/service/impl/SeckillServiceImpl.java`
- `src/main/java/com/example/common/SeckillRedisService.java`
- `src/main/resources/seckill.lua`
- `src/main/java/com/example/listener/SeckillOrderListener.java`
- `src/main/java/com/example/mapper/SeckillCouponMapper.java`
- `src/main/java/com/example/common/SoldOutCache.java`

## 5. 秒杀限流与压测验证

### 简历表述

基于 JMeter 构造高并发抢券场景进行压测，在本机环境下测得秒杀接口吞吐稳定约 3800 QPS；结合压测结果接入 Sentinel 并将限流阈值设置为 2500 QPS，有效控制突发流量并避免系统过载。压测期间库存扣减与订单落库保持一致，无超卖情况。

### Sentinel 接入方式

代码入口：`SentinelConfig`、`SeckillController`

秒杀接口是系统中最容易被瞬时流量打爆的入口，因此项目只对核心抢购资源做入口保护：

```text
资源名：seckill:grab
限流类型：QPS
默认阈值：配置项 app.sentinel.seckill.grab-qps
```

`SeckillController.grab` 使用 `@SentinelResource` 标记资源。如果 Sentinel 触发限流，请求不会进入秒杀业务逻辑，而是走 `handleGrabBlocked`，返回 HTTP 429 和“当前抢购人数过多，请稍后再试”。

### 为什么选择 QPS 限流

秒杀入口的主要风险是短时间内请求流量过大，导致 Tomcat、Redis、RabbitMQ 或 MySQL 后续链路承压。因此这里更适合使用 QPS 限流，限制单位时间进入抢购逻辑的请求数量。

并发线程数限流更适合保护慢接口，例如外部服务调用、长事务或容易堆积线程的接口。当前秒杀入口大部分逻辑在 Redis/Lua 和 MQ 发送中完成，单次处理很快，因此用 QPS 作为入口保护指标更直观。

### 压测口径

JMeter 压测重点不是“发起了多少线程”，而是系统在稳定状态下能持续处理多少请求，并观察延迟和错误率。

建议记录的数据：

- 并发线程数：例如 10、50、100、200、300。
- Throughput：JMeter 聚合报告中的吞吐量。
- Average RT：平均响应时间。
- P95 RT：95% 请求的响应时间。
- Error Rate：业务失败、HTTP 429、HTTP 400 等比例。
- Redis 库存扣减结果。
- MySQL `seckill_coupon.remaining_qty` 和 `seckill_order` 落库数量。
- RabbitMQ 队列是否明显堆积。

当前本机压测结论：

- 50 到 200 并发区间吞吐稳定在约 3800 QPS。
- 300 并发时吞吐下降、P95 上升，说明系统开始进入过载区。
- 因此 Sentinel 阈值设置为 2500 QPS，保留一定余量给 Redis、MQ 消费和 MySQL 落库。

### 主要代码入口

- `src/main/java/com/example/config/SentinelConfig.java`
- `src/main/java/com/example/config/SentinelProperties.java`
- `src/main/java/com/example/controller/SeckillController.java`
- `src/main/resources/application.yml`
- `src/main/resources/application-dev.yml`
- `benchmark/jmeter/seckill-single-user-simple.jmx`
- `benchmark/jmeter/seckill-single-user-grab-benchmark.jmx`

## 6. 交易状态与幂等控制

### 简历表述

基于死信交换机 + TTL 实现订单超时取消，消费延迟消息后通过订单状态机校验订单状态，仅对待支付订单执行取消及库存回补；在支付发券、优惠券核销及 MQ 消费链路中增加幂等校验，避免重复消费和并发操作导致的数据不一致。

### 秒杀订单超时取消

代码入口：`RabbitMQConfig`、`SeckillOrderListener`

秒杀订单创建后，订单状态为 `PENDING`。如果用户在 15 分钟内没有支付，就需要取消订单并回补库存。

实现方式：

1. 秒杀订单落库成功后，发送 `SeckillOrderTimeoutMessage` 到 `seckill.order.delay.queue`。
2. 延迟队列设置 TTL：`SECKILL_ORDER_PAY_TTL_MS = 15 * 60 * 1000`。
3. 消息过期后进入死信交换机 `seckill.order.dlx.exchange`。
4. 死信交换机把消息路由到 `seckill.order.timeout.queue`。
5. `SeckillOrderListener.handleOrderTimeout` 消费超时消息。
6. 只有订单当前状态仍为 `PENDING` 时，才更新为 `CANCELLED`。
7. 取消成功后回补 MySQL 秒杀库存、Redis 库存和 Redis 用户抢购标记。
8. 清理本地售罄缓存。

关键点是状态条件更新：

```text
WHERE order_id = ?
  AND status = PENDING
```

如果订单已经支付，超时消息到达后不会把订单误取消。

### 团购订单超时取消

代码入口：`GroupPackageServiceImpl`、`GroupPackageOrderTimeoutListener`

团购订单创建后同样先进入 `PENDING` 状态，并发送延迟消息。超时消息到达后调用 `cancelExpiredOrder`：

1. 查询订单。
2. 如果订单不存在或状态不是 `PENDING`，直接返回。
3. 使用 `WHERE status = PENDING` 更新为 `CANCELLED`。
4. 更新成功后回补团购套餐库存和销量。

### 支付幂等

代码入口：`SeckillServiceImpl.payOrder`、`GroupPackageServiceImpl.payOrder`

支付接口都使用状态机控制：

- 只有 `PENDING` 订单可以更新为 `PAID`。
- 已经是 `PAID` 的订单再次支付时直接返回当前状态，不重复扣款。
- 已取消、已退款或其他状态不会继续执行支付。

团购支付中，订单状态先从 `PENDING` 变为 `PAID`，成功后才扣钱包和核销优惠券。这样并发重复请求只有一个能成功更新订单状态，其余请求会被状态条件拦截。

### 优惠券核销幂等

代码入口：`CouponDomainService.consumeCoupon`、`GroupPackageServiceImpl.verifyOrder`

优惠券使用时通过条件更新控制：

```text
WHERE user_coupon_id = ?
  AND user_id = ?
  AND status = 0
```

只有未使用优惠券能变为已使用。如果并发重复核销，只有第一次更新成功，后续请求会得到“优惠券状态变动，请重试”或当前已处理状态。

团购订单核销也是类似思路：

- 已核销 `USED` 的订单再次核销，直接返回订单详情。
- 只有 `PAID` 订单能更新为 `USED`。
- 商户必须是订单所属商户的拥有者。

### MQ 消费幂等

代码入口：`SeckillOrderListener.handleSeckillOrder`

RabbitMQ 消息可能因为网络、消费者异常或手动 `nack` 产生重复投递。秒杀订单消费端通过两层方式保证幂等：

1. 消费开始先按 `orderId` 查询订单，已存在则直接 ack。
2. 插入订单时如果触发主键重复，会捕获 `DuplicateKeyException` 并 ack。

另外 MySQL 库存扣减使用 `remaining_qty > 0` 条件更新，避免重复消息导致库存负数。

### 主要代码入口

- `src/main/java/com/example/config/RabbitMQConfig.java`
- `src/main/java/com/example/listener/SeckillOrderListener.java`
- `src/main/java/com/example/listener/GroupPackageOrderTimeoutListener.java`
- `src/main/java/com/example/service/impl/SeckillServiceImpl.java`
- `src/main/java/com/example/service/impl/GroupPackageServiceImpl.java`
- `src/main/java/com/example/service/domain/CouponDomainService.java`
- `src/main/java/com/example/enums/OrderStatus.java`

## 建议最终简历版本

下面是更贴近当前代码、面试时更好解释的一版：

```text
⚫ 商户搜索服务优化：基于 Elasticsearch + IK 分词器构建商户搜索索引，支持商户名称中文分词检索、模糊匹配与搜索建议；在 ES 文档中冗余封面图、评分、营业时间等卡片字段，搜索结果页可直接返回商户卡片数据，减少搜索后回表 MySQL 的查询链路。

⚫ 商户缓存体系设计：针对商户详情、分类列表等高频访问场景设计 Caffeine + Redis 多级缓存体系；详情缓存结合空值缓存、逻辑过期与互斥锁解决缓存穿透、热点 Key 重建和缓存击穿问题；列表缓存基于分类 version + queryHash 构建分页缓存 Key，通过版本号命名空间实现分类级快速失效，避免 Redis 扫描删除大量 Key。

⚫ 数据同步链路建设：引入 Canal 监听 MySQL binlog，并通过 RabbitMQ 分发商户变更事件，异步刷新 Redis 商户缓存与 Elasticsearch 索引，实现缓存与搜索索引更新解耦，降低业务代码直接双写带来的维护成本与一致性风险。

⚫ 优惠券秒杀系统实现：基于 Redis + Lua 脚本完成库存扣减与抢购资格校验，保证高并发抢券原子性；结合 Caffeine 本地售罄缓存快速拦截无效请求，并通过 RabbitMQ 异步创建秒杀订单削峰写入 MySQL，使用雪花算法生成全局唯一订单 ID，通过数据库条件更新兜底库存扣减，避免超卖。

⚫ 秒杀限流与压测验证：基于 JMeter 构造高并发抢券场景进行压测，在本机环境下测得秒杀接口吞吐稳定约 3800 QPS；结合压测结果接入 Sentinel 并将限流阈值设置为 2500 QPS，有效控制突发流量并避免系统过载，压测期间库存扣减与订单落库保持一致，无超卖情况。

⚫ 交易状态与幂等控制：基于死信交换机 + TTL 实现订单超时取消，消费延迟消息后通过订单状态机校验订单状态，仅对待支付订单执行取消及库存回补；在支付发券、优惠券核销及 MQ 消费链路中增加幂等校验，避免重复消费和并发操作导致的数据不一致。
```
