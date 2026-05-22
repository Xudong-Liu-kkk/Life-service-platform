# 商户缓存设计说明

本文说明当前项目中商户相关缓存的完整逻辑，重点区分三件事：

- 商户详情缓存：缓存单个商户完整展示信息。
- 商户列表缓存：缓存某组列表筛选条件下的一页商户卡片。
- ES 搜索索引：用于关键词搜索，不走商户列表缓存。

## 入口分工

### 商户列表接口

接口：

```text
GET /api/merchant
```

对应代码：

```text
MerchantController.list
MerchantServiceImpl.list
MerchantListCacheServiceImpl
```

职责：

- 分类列表。
- 附近商户。
- 评分最高。
- 最新入驻。

这个接口现在不再使用 `keyword` 做搜索过滤。`keyword` 参数暂时保留是为了兼容旧前端和旧接口签名，但服务层不会根据它筛选商户，也不会把它放进列表缓存 key。

### 搜索接口

接口：

```text
GET /api/search/all
```

对应代码：

```text
SearchController.searchAll
SearchServiceImpl.searchAll
ElasticsearchMerchantSearchRepository.search
```

职责：

- 关键词搜索。
- 搜索结果页的商户、用户、笔记结果。
- 商户名称模糊匹配。
- 搜索页中的商户分类过滤。

搜索商户优先走 ES 的 `life_merchant` 索引。ES 文档里已经保存了搜索页卡片需要的字段，所以搜索结果不会再通过商户详情缓存回查。

## 商户详情缓存

### 目标

详情缓存回答的问题是：

```text
某个 merchantId 对应的完整 MerchantVO 是什么？
```

它服务于：

- 商户详情页。
- 商户列表卡片组装时复用单个商户信息。
- 附近商户卡片组装。
- 评分、评价数、分类名等补充字段复用。

### Key

Redis key：

```text
cache:merchant:detail:{merchantId}
```

示例：

```text
cache:merchant:detail:1001
```

### 两层缓存

详情缓存有两层：

```text
Caffeine 本地缓存
Redis 缓存
```

读取顺序：

```text
先查 Caffeine
再查 Redis
都没命中则回源数据库
```

本地缓存配置：

```text
最大 10000 条
写入后 30 秒过期
```

Redis 正常值 TTL：

```text
物理 TTL：2 小时
逻辑过期时间：30 分钟 + 0 到 10 分钟随机时间
```

逻辑过期时间用于判断是否需要后台重建缓存；物理 TTL 保证逻辑过期后 Redis 中仍保留一份可返回的旧数据。随机时间用于避免大量商户缓存同一时间进入重建。

### 读取流程

以商户详情页为例：

```text
MerchantController.getDetail
-> MerchantServiceImpl.getDetail
-> MerchantDetailCacheService.getOrLoad
```

流程：

1. 如果 `merchantId` 为空，直接视为缓存未命中。
2. 查询 Caffeine。
3. Caffeine 命中则直接返回。
4. Caffeine 未命中，查询 Redis。
5. Redis 没有 key，进入互斥锁回源流程。
6. Redis 命中空串，说明是空值缓存，返回 empty hit。
7. Redis 命中 JSON 且未逻辑过期，反序列化为 `MerchantVO`，写回 Caffeine，然后返回。
8. Redis 命中 JSON 但已逻辑过期，当前线程仍返回旧数据。
9. 逻辑过期时如果抢到互斥锁，则提交后台线程查询数据库并刷新 Redis 与 Caffeine。
10. Redis 未命中时只有抢到互斥锁的线程查询数据库，其他线程短暂重试读取缓存。
11. 数据库存在商户，组装 `MerchantVO`，写入详情缓存。
12. 数据库不存在商户，写入空值缓存。

### 逻辑过期与互斥锁

Redis 正常值不是直接保存 `MerchantVO`，而是保存一个缓存包裹对象：

```json
{
  "merchantVO": { "...": "..." },
  "logicalExpireAt": "2026-05-22T16:00:00"
}
```

逻辑过期命中时，当前请求不阻塞回源，而是直接返回旧值；只有抢到以下锁的线程会异步重建缓存：

```text
lock:merchant:detail:{merchantId}
```

Redis 未命中时也使用同一个互斥锁做兜底，防止大量请求同时回源数据库。锁写入时带 10 秒过期时间，释放时会校验 token，避免锁过期后误删其他线程新拿到的锁。

### 空值缓存

当商户不存在时，Redis 写入空字符串：

```text
cache:merchant:detail:{merchantId} = ""
```

空值缓存 TTL：

```text
5 分钟
```

作用：

- 防止不存在的商户 ID 被反复请求时一直打数据库。
- TTL 较短，避免后续真实创建同 ID 数据时被长期误判。

### 写入流程

当服务层组装出完整 `MerchantVO` 后：

```text
MerchantDetailCacheService.put(vo)
```

会同时写：

```text
Caffeine
Redis
```

列表页中每个商户卡片会调用：

```text
MerchantServiceImpl.getOrBuildMerchantVO
```

这个方法会先查详情缓存。如果命中，直接复用；如果没命中，查询分类、评分、评价数等字段组装 VO，再写入详情缓存。

### 失效场景

商户详情缓存会在以下场景失效：

- 商户创建。
- 商户修改。
- 商户审核状态变化后同步消息被消费。
- 评价新增。
- 评价删除。
- MQ 商户同步消息消费成功。

失效方法：

```text
MerchantDetailCacheService.evict(merchantId)
```

会同时删除：

```text
Caffeine 中的 merchantId
Redis 中的 cache:merchant:detail:{merchantId}
```

## 商户列表缓存

### 目标

列表缓存回答的问题是：

```text
某一组列表条件下，第 N 页商户卡片是什么？
```

它缓存的是分页列表结果，不是单个商户详情。

### 缓存内容

Redis 中保存的是轻量快照 `PageSnapshot`：

```text
current
size
total
records
```

没有直接保存 MyBatis-Plus 的 `Page` 对象，避免缓存格式依赖分页框架内部结构。

### Key

Redis key 格式：

```text
cache:merchant:list:{version}:{queryHash}
```

示例：

```text
cache:merchant:list:1:4f5a0c9e...
```

其中：

- `version` 来自 `cache:merchant:list:version`。
- `queryHash` 是查询条件标准化后做 MD5。

### 查询条件

当前列表缓存 key 只包含会影响 `/api/merchant` 结果的参数：

```text
page
size
categoryId
sortBy
lat
lng
radiusKm
```

不包含：

```text
keyword
```

原因：

- `/api/merchant` 不再承担关键词搜索。
- 关键词搜索统一由 `/api/search/all` 走 ES。
- 不把 `keyword` 放进列表缓存 key，可以减少无意义缓存分片。

### 两层缓存

列表缓存也有两层：

```text
Caffeine 本地缓存
Redis 缓存
```

读取顺序：

```text
先查 Caffeine
再查 Redis
都没命中则回源数据库或 GEO
```

本地缓存配置：

```text
最大 2000 条
写入后 20 秒过期
```

Redis TTL：

```text
10 分钟 + 0 到 3 分钟随机时间
```

### 读取流程

列表接口流程：

```text
MerchantController.list
-> MerchantServiceImpl.list
```

服务层先构造查询对象：

```text
Query(page, size, categoryId, sortBy, lat, lng, radiusKm)
```

然后：

1. 调用 `MerchantListCacheService.get(query)`。
2. 内部生成 key。
3. 查询 Caffeine。
4. Caffeine 命中，转回 `Page<MerchantVO>` 返回。
5. Caffeine 未命中，查询 Redis。
6. Redis 命中，反序列化 `PageSnapshot`，写回 Caffeine，再返回。
7. Redis 未命中，服务层回源查询。

### 回源查询分支

缓存未命中后，按排序类型分支：

#### nearby

条件：

```text
sortBy=nearby
lat/lng 不为空
```

流程：

```text
Redis GEO 找附近商户 ID
-> 数据库补齐有效商户
-> 过滤分类
-> 复用详情缓存组装 MerchantVO
-> 按距离排序
```

如果 Redis GEO 没结果，会走数据库兜底计算距离。

#### rating / popular

流程：

```text
数据库查分类下有效商户
-> 复用详情缓存组装 MerchantVO
-> 按 avgRating、reviewCount、createdAt 排序
-> 内存分页
```

#### latest

流程：

```text
数据库分页查分类下有效商户
-> 按 createdAt 倒序
-> 复用详情缓存组装 MerchantVO
```

### 写入流程

回源查询得到 `Page<MerchantVO>` 后：

```text
MerchantListCacheService.put(query, page)
```

会同时写：

```text
Caffeine
Redis
```

### 失效方式

列表缓存不扫描删除所有 key，而是使用版本号整体失效。

版本 key：

```text
cache:merchant:list:version
```

失效方法：

```text
MerchantListCacheService.evictAll()
```

做两件事：

```text
清空 Caffeine
Redis version 自增
```

例如原 key：

```text
cache:merchant:list:1:aaaa
```

失效后版本变成 2，新请求会读取：

```text
cache:merchant:list:2:aaaa
```

旧 key 不会被使用，等 TTL 到期自然删除。

### 失效场景

列表缓存会在以下场景失效：

- 商户创建。
- 商户修改。
- 商户审核状态变化后 MQ 消息被消费。
- 评价新增。
- 评价删除。
- 商户同步消息消费成功。

原因：

- 商户名称、分类、封面、营业时间会影响列表卡片。
- 评价会影响评分和评价数。
- 商户状态会影响是否展示。

## ES 搜索和缓存的关系

搜索接口：

```text
GET /api/search/all
```

商户搜索优先走：

```text
life_merchant ES 索引
```

ES 文档字段包括：

```text
id
name
categoryId
categoryName
address
coverImage
status
latitude
longitude
createdAt
businessHours
avgRating
reviewCount
```

所以搜索结果页的商户卡片可以直接由 ES 返回，不再查：

```text
商户列表缓存
商户详情缓存
数据库
```

只有 ES 不可用或没有启用时，`SearchServiceImpl` 才会走数据库兜底。

## 当前设计总结

```text
/api/merchant
  -> 分类、附近、评分、最新列表
  -> 走商户列表缓存
  -> 列表卡片复用商户详情缓存

/api/merchant/{id}
  -> 商户详情
  -> 走商户详情缓存

/api/search/all
  -> 关键词搜索
  -> 优先走 ES
  -> 不走商户列表缓存
  -> 正常情况下不走商户详情缓存
```

这样分工后，列表接口只负责稳定展示，搜索接口只负责关键词检索，两套缓存的职责也更加清楚。
