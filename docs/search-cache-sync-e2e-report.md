# 搜索、缓存、Canal、MQ 端到端联调报告

这份文档记录的是本次在本地环境里做的真实联调结果，目标是确认：

- MySQL 商户变更能通过 Canal 读到 binlog
- 变更能通过 RabbitMQ 转发
- ES 的 `life_merchant` 索引能被同步更新
- Redis 中的商户详情缓存和列表缓存能正确失效
- 搜索、缓存、Canal、MQ 这条链路可以闭环

## 1. 联调环境

- 后端：Spring Boot 本地启动
- MySQL：宿主机本地实例
- Canal：Docker 部署
- RabbitMQ：本地可达
- Redis：本地可达，业务使用 DB 1
- Elasticsearch：本地可达

## 2. 先修复的关键问题

联调前发现一个真实问题：Canal Server 监听的是新库名 `life_service_platform`，但 Spring Boot 侧的订阅过滤器还停留在旧库名，导致变更无法被应用消费。

已修正为：

- `src/main/java/com/example/canal/CanalProperties.java`
- `src/main/resources/application.yml`
- `src/main/resources/application-dev.yml`
- `src/test/java/com/example/ApplicationDevProfileConfigTest.java`

修正后，Spring Boot 侧已经能正常订阅：

```text
life_service_platform\..*
```

## 3. 真实联调链路

实际验证的链路如下：

```text
MySQL 商户数据变更
  -> binlog
  -> Canal 读取 binlog
  -> Spring Boot 拉取 Canal 事件
  -> 组装 MerchantSyncEvent
  -> RabbitMQ 发送消息
  -> MerchantSyncListener 消费消息
  -> 更新 ES 的 life_merchant 索引
  -> 删除 cache:merchant:detail:{id}
  -> 递增 cache:merchant:list:version
```

## 4. 真实验证结果

### 4.1 MySQL binlog

确认开启并满足同步要求：

- `log_bin = ON`
- `binlog_format = ROW`
- `binlog_row_image = FULL`
- `server_id != 0`

### 4.2 Canal

Canal 日志确认已订阅到正确库表过滤器：

```text
subscribe filter change to life_service_platform\..*
```

### 4.3 RabbitMQ

验证了消息会正常发布和消费：

- exchange：`merchant.sync.exchange`
- queue：`merchant.sync.queue`
- routing key：`merchant.sync`

队列没有堆积，consumer 正常工作。

### 4.4 Elasticsearch

重建索引成功，`life_merchant` 索引数量正常，搜索接口能返回商户卡片数据。

搜索页直接使用 ES 文档字段展示，避免为卡片批量回表。

### 4.5 Redis

确认了两类缓存行为：

- 商户详情缓存：`cache:merchant:detail:{id}`
- 商户列表缓存：`cache:merchant:list:version` + `cache:merchant:list:{version}:{queryHash}`

商户更新后：

- 详情缓存会被删除
- 列表缓存版本号会递增，旧缓存自然失效

## 5. 实际变更验证

选取商户 `id=147` 做联调。

### 第一次变更

将商户名称从 `暖汤居` 改为 `暖汤居-联调`，结果：

- Canal 成功读到 binlog
- RabbitMQ 消息发布和消费正常
- ES 文档同步更新
- Redis 详情缓存被删除
- Redis 列表缓存版本号递增

### 恢复数据

随后将商户名称恢复回 `暖汤居`，结果再次正常：

- ES 文档再次更新
- RabbitMQ 继续正常流转
- Redis 列表版本继续递增
- 重新访问详情页后，详情缓存重新写回 Redis

## 6. 自动化验证

已执行并通过以下测试：

```powershell
mvn "-Dtest=ApplicationDevProfileConfigTest,MerchantSyncListenerTest,CanalMerchantBinlogRelayTest,MerchantDetailCacheServiceTest,MerchantListCacheServiceTest,ElasticsearchMerchantSearchRepositoryTest,SearchServiceTest" test
```

结果：

- `29` tests run
- `0` failures
- `0` errors

## 7. 当前结论

这次联调已经确认：

1. MySQL -> Canal -> MQ -> ES 的同步链路是通的
2. Redis 商户详情缓存和列表缓存的失效策略是有效的
3. 搜索页可以稳定依赖 ES 返回结果
4. 商户更新后，搜索结果和缓存能跟着同步收敛

商户 `147` 已恢复原始名称，没有留下联调脏数据。

