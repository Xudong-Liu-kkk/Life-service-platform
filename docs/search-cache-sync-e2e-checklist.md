# 搜索、缓存、Canal、MQ 端到端验证清单

这份清单用来确认商户数据从 MySQL 变更后，是否能同步到 ES，并正确失效 Redis 商户缓存。

## 一、链路总览

```text
商户数据写入 MySQL
  -> MySQL binlog
  -> Canal Docker 读取 binlog
  -> Spring Boot CanalClientRunner 拉取事件
  -> MerchantBinlogRelay 转成 MerchantSyncEvent
  -> RabbitMQ merchant.sync.exchange
  -> RabbitMQ merchant.sync.queue
  -> MerchantSyncListener 消费
  -> 更新 life_merchant ES 索引
  -> 删除 cache:merchant:detail:{id}
  -> 递增 cache:merchant:list:version
```

搜索页读取的是 ES 的 `life_merchant` 索引。商户详情页和普通分类/附近列表走商户缓存：先读本地 Caffeine，再读 Redis，未命中才查 MySQL。

## 二、启动前检查

### 1. MySQL binlog

```powershell
& 'D:\java-develop\mysql-9.1.0-winx64\bin\mysql.exe' `
  --user=root `
  --password=647383 `
  --host=127.0.0.1 `
  --port=3306 `
  --execute="SHOW VARIABLES WHERE Variable_name IN ('log_bin','binlog_format','binlog_row_image','server_id');"
```

期望：

- `log_bin = ON`
- `binlog_format = ROW`
- `binlog_row_image = FULL`
- `server_id` 不是 0

### 2. Canal

```powershell
docker compose -f docker/canal/docker-compose.yml ps
docker exec canal-server sh -lc "tail -n 80 /home/admin/canal-server/logs/example/example.log"
```

期望日志里能看到 Canal 已经找到 binlog 位点并开始 dump。

### 3. RabbitMQ

项目使用：

```text
exchange: merchant.sync.exchange
queue:    merchant.sync.queue
routing:  merchant.sync
```

后端启动后，RabbitMQ 中应该能看到这个 exchange、queue 和 binding。

### 4. Elasticsearch

重建索引：

```http
POST /api/admin/search/merchants/rebuild
```

期望返回重建数量大于 0。然后检查：

```http
GET http://localhost:9200/life_merchant/_count
GET http://localhost:9200/life_merchant/_search?q=name:火锅
```

## 三、验证商户详情缓存

1. 打开任意商户详情页，例如：

```http
GET /api/merchants/{merchantId}
```

2. 查 Redis DB 1：

```powershell
docker exec -it <redis容器名> redis-cli -n 1 keys "cache:merchant:detail:*"
docker exec -it <redis容器名> redis-cli -n 1 get "cache:merchant:detail:{merchantId}"
```

期望能看到：

```text
cache:merchant:detail:{merchantId}
```

值是序列化后的 `MerchantVO`。如果商户不存在，会缓存空字符串，防止缓存穿透。

## 四、验证商户列表缓存

1. 打开首页分类或附近商户列表：

```http
GET /api/merchants?categoryId=...&page=1&size=10
GET /api/merchants/nearby?lat=...&lng=...&radiusKm=...
```

2. 查 Redis DB 1：

```powershell
docker exec -it <redis容器名> redis-cli -n 1 get "cache:merchant:list:version"
docker exec -it <redis容器名> redis-cli -n 1 keys "cache:merchant:list:*"
```

期望能看到：

```text
cache:merchant:list:version
cache:merchant:list:{version}:{queryHash}
```

列表缓存 key 里不包含 `keyword`。分类内搜索已经交给 ES，普通商户列表只缓存分类、排序、分页、经纬度、半径这些列表参数。

## 五、验证 Canal + MQ + ES + 缓存失效

选一个已存在商户 id，例如 `merchantId = 1001`。

### 1. 先制造缓存

打开商户详情页和分类列表，让 Redis 里出现：

```text
cache:merchant:detail:1001
cache:merchant:list:{version}:{queryHash}
```

### 2. 修改 MySQL 商户名称

```powershell
& 'D:\java-develop\mysql-9.1.0-winx64\bin\mysql.exe' `
  --user=root `
  --password=647383 `
  --host=127.0.0.1 `
  --port=3306 `
  --database=life_service_platform `
  --execute="UPDATE merchant SET name = CONCAT(name, 'A') WHERE id = 1001;"
```

### 3. 观察后端日志

后端应该出现 Canal 或 MQ 消费相关日志。如果没有日志，但功能正常，也可以直接看下面三个结果。

### 4. 检查 Redis 缓存失效

```powershell
docker exec -it <redis容器名> redis-cli -n 1 get "cache:merchant:detail:1001"
docker exec -it <redis容器名> redis-cli -n 1 get "cache:merchant:list:version"
```

期望：

- `cache:merchant:detail:1001` 被删除，下一次详情查询会重新写入。
- `cache:merchant:list:version` 递增，旧列表缓存自然失效。

### 5. 检查 ES 更新

```http
GET http://localhost:9200/life_merchant/_doc/1001
```

期望 `_source.name` 是修改后的商户名。

### 6. 检查搜索页

在前端搜索修改后的商户名称，期望能搜索到该商户，并且卡片展示来自 ES 文档里的：

- `name`
- `categoryName`
- `address`
- `coverImage`
- `avgRating`
- `reviewCount`
- `businessHours`
- `latitude`
- `longitude`

## 六、本次已补的自动化验证

以下测试覆盖不依赖 Docker 的核心逻辑：

```powershell
mvn "-Dtest=DemoDataImagePoolTest,MerchantSyncListenerTest,CanalMerchantBinlogRelayTest,MerchantDetailCacheServiceTest,MerchantListCacheServiceTest,ElasticsearchMerchantSearchRepositoryTest,SearchServiceTest" test
```

它们分别验证：

- 演示分类都有多张本地图片，不再整类退回单图。
- Canal binlog 能被转成商户同步事件。
- MQ 消费商户同步事件后会更新 ES，并失效详情缓存和列表缓存。
- 商户详情缓存、本地缓存、Redis 空值缓存能工作。
- 商户列表缓存按版本号失效。
- ES 映射使用 IK 分词器，搜索页优先使用 ES 结果。

## 七、常见问题

### Redis 看不到商户详情缓存

优先确认当前请求是不是走到了 `/api/merchants/{id}` 详情接口。如果只是搜索页展示结果，搜索页现在尽量直接用 ES 文档，不一定会写详情缓存。

### 控制台还有 SQL

这是正常的，但要区分来源：

- 搜索页商户卡片：优先 ES，不应该为了卡片批量回表。
- 详情页第一次打开：缓存未命中会查 MySQL，然后写 Redis。
- 列表页第一次打开：列表缓存未命中会查 MySQL，然后写 Redis。
- Canal/MQ 同步：监听器为了重建 ES 文档，会按 merchantId 回表一次。

### ES 搜不到新商户

检查顺序：

1. `merchant.sync.queue` 是否有堆积消息。
2. `MerchantSyncListener` 是否消费报错。
3. `life_merchant` 是否存在该文档。
4. 商户 `status` 是否为 1。
5. ES 是否已安装 IK 分词器并重建过索引。
