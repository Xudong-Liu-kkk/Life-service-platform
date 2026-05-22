# Canal Docker 简明配置

这份文档只保留最核心的内容：为什么要这么配，以及在你电脑上怎么做。

## 目标

用 Docker 跑 Canal，监听你本机 MySQL 的 binlog，把商户变更传到应用里的 MQ。

## 核心链路

```text
MySQL -> Canal(Docker) -> Spring Boot -> RabbitMQ -> 商户同步
```

## 第一步：确认 MySQL 已开启 binlog

### 为什么要做

Canal 只能读 MySQL 的 binlog。没开 binlog，它就没东西可监听。

### 你电脑上怎么查

你的 MySQL 在这里：

```text
D:\java-develop\mysql-9.1.0-winx64
```

执行这个命令查看状态：

```powershell
& 'D:\java-develop\mysql-9.1.0-winx64\bin\mysql.exe' `
  --user=root `
  --password=647383 `
  --host=127.0.0.1 `
  --port=3306 `
  --execute="SHOW VARIABLES WHERE Variable_name IN ('log_bin','binlog_format','binlog_row_image','server_id');"
```

你需要看到：

- `log_bin = ON`
- `binlog_format = ROW`
- `binlog_row_image = FULL`

如果不是这个结果，就要先改 MySQL 配置。

## 第二步：创建 Canal 账号

### 为什么要做

Canal 需要一个只读加复制权限的账号，才能读 binlog。

### 你电脑上怎么做

执行：

```powershell
& 'D:\java-develop\mysql-9.1.0-winx64\bin\mysql.exe' `
  --user=root `
  --password=647383 `
  --host=127.0.0.1 `
  --port=3306 `
  --execute="CREATE USER IF NOT EXISTS 'canal'@'%' IDENTIFIED BY 'canal'; ALTER USER 'canal'@'%' IDENTIFIED BY 'canal'; GRANT SELECT, REPLICATION SLAVE, REPLICATION CLIENT ON *.* TO 'canal'@'%'; FLUSH PRIVILEGES;"
```

## 第三步：启动 Canal Docker

### 为什么要做

Canal 是专门监听 binlog 的服务，放在 Docker 里最方便。

### 你电脑上怎么做

项目里已经配好了：

- [`docker/canal/docker-compose.yml`](../docker/canal/docker-compose.yml)
- [`docker/canal/conf/canal.properties`](../docker/canal/conf/canal.properties)
- [`docker/canal/conf/example/instance.properties`](../docker/canal/conf/example/instance.properties)

直接启动：

```powershell
docker compose -f docker/canal/docker-compose.yml up -d
```

它会做两件事：

- 映射 `11111` 端口，给 Spring Boot 连接
- 通过 `host.docker.internal` 连回你宿主机的 MySQL

## 第四步：让 Spring Boot 去连 Canal

### 为什么要做

你项目里不是让 Canal 直接发 MQ，而是让 Spring Boot 先接 binlog，再转成业务消息发 MQ。这样业务逻辑更清楚。

### 你电脑上怎么做

应用里 Canal 配置在：

[`src/main/resources/application.yml`](../src/main/resources/application.yml)

关键项是：

```yaml
canal:
  enabled: ${CANAL_ENABLED:true}
  host: 127.0.0.1
  port: 11111
  destination: example
```

只要后端重启，它就会连本机 `127.0.0.1:11111`。

## 第四步补充：binlog 怎么转成 MQ 消息

### 为什么要这么设计

Canal 只负责“读 binlog”，不直接管业务。真正要更新什么数据、发什么消息，交给 Spring Boot 做，代码更好维护。

### 具体怎么走

1. `CanalClientRunner` 连接 Canal Server。
2. 它从 `example` destination 拉 binlog 事件。
3. 每条事件交给 `MerchantBinlogRelay`。
4. `MerchantBinlogRelay` 判断是哪张表变了：
   - `merchant`
   - `review`
   - `group_package`
   - `category`
5. 它把这些变更统一转换成 `MerchantSyncEvent`。
6. `MerchantSyncEventPublisherImpl` 用 RabbitMQ 发到：

```text
merchant.sync.exchange -> merchant.sync.queue
```

7. `MerchantSyncListener` 消费这条 MQ 消息：
   - 更新 ES 商户索引
   - 失效 Redis 商户详情缓存

### 你可以把它理解成

```text
MySQL 改数据
  -> Canal 读到变更
  -> Spring Boot 识别变更属于哪个商户
  -> RabbitMQ 发同步消息
  -> 监听器更新索引和缓存
```

### 关键代码位置

- [`src/main/java/com/example/canal/CanalClientRunner.java`](../src/main/java/com/example/canal/CanalClientRunner.java)
- [`src/main/java/com/example/canal/MerchantBinlogRelay.java`](../src/main/java/com/example/canal/MerchantBinlogRelay.java)
- [`src/main/java/com/example/service/impl/MerchantSyncEventPublisherImpl.java`](../src/main/java/com/example/service/impl/MerchantSyncEventPublisherImpl.java)
- [`src/main/java/com/example/listener/MerchantSyncListener.java`](../src/main/java/com/example/listener/MerchantSyncListener.java)
- [`src/main/java/com/example/config/RabbitMQConfig.java`](../src/main/java/com/example/config/RabbitMQConfig.java)

## 第五步：验证它真的在工作

### 为什么要做

看起来启动成功，不代表真的能读到 binlog。

### 你电脑上怎么查

1. 看 Docker 容器状态：

```powershell
docker compose -f docker/canal/docker-compose.yml ps
```

2. 看 Canal 日志：

```powershell
docker exec canal-server sh -lc "tail -n 120 /home/admin/canal-server/logs/example/example.log"
```

你要看到类似：

```text
find start position successfully
the next step is binlog dump
```

3. 你也可以直接改一条商户数据，观察后端是否收到同步消息。

## 这次真正用到的配置

- `docker/canal/docker-compose.yml`
  - Canal 容器
  - 端口 `11111`
  - `host.docker.internal`

- `docker/canal/conf/canal.properties`
  - `canal.serverMode = tcp`
  - `canal.destinations = example`

- `docker/canal/conf/example/instance.properties`
  - 连接 `host.docker.internal:3306`
  - 监听 `life_service_platform`

- `src/main/resources/application.yml`
  - Spring Boot 连 `127.0.0.1:11111`

## 你现在只要记住的事

1. MySQL 开 binlog
2. 建 `canal` 账号
3. `docker compose up -d`
4. 重启后端

其他细节都是为了让这四步真的能跑通。
