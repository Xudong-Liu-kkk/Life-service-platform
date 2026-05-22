# Canal Docker 部署

这个目录提供 Canal Server 的 Docker 部署，用来监听宿主机 MySQL 的 binlog，并把商户变更推送到应用里的 MQ。

完整的配置记录见：[docs/canal-docker-binlog-sync.md](../../docs/canal-docker-binlog-sync.md)

## 启动前准备

1. MySQL 必须开启 binlog，并满足：
   - `server-id` 已配置且唯一
   - `binlog_format=ROW`
   - `binlog_row_image=FULL`
   - 参考配置示例：

```ini
[mysqld]
server-id=3307
log-bin=mysql-bin
binlog-format=ROW
binlog-row-image=FULL
```

2. 创建 Canal 账号并授权：

```sql
CREATE USER 'canal'@'%' IDENTIFIED BY 'canal';
GRANT SELECT, REPLICATION SLAVE, REPLICATION CLIENT ON *.* TO 'canal'@'%';
FLUSH PRIVILEGES;
```

3. 确认宿主机 MySQL 可以被 Docker 访问，Windows / Docker Desktop 通常可直接用 `host.docker.internal`。
4. 本项目默认监听数据库 `life_service_platform`，如果你的数据库名不同，记得同步修改 `docker/canal/conf/example/instance.properties` 里的过滤规则。

## 启动

在 `docker/canal` 目录下执行：

```bash
docker compose up -d
```

启动后可以看日志：

```bash
docker compose logs -f canal-server
```

## 说明

- `destination` 默认使用 `example`，和项目里的 `canal.destination` 保持一致。
- 应用侧 Canal 客户端默认关闭，需要把 `application.yml` 里的 `canal.enabled` 打开后才会开始消费。
- Java 应用连接 Canal Server 时，默认地址是 `127.0.0.1:11111`；如果你的应用也跑在容器里，再改成容器网络地址。
- 这条链路是 `MySQL binlog -> Canal -> RabbitMQ -> MerchantSyncListener -> ES / Redis`。

## 启动顺序

1. 启动 MySQL，并确认 binlog 配置生效。
2. 启动 Canal：

```bash
docker compose up -d
```

3. 把应用里的 `canal.enabled` 打开，重启 Spring Boot。
4. 修改商户、分类、评价等数据后，观察：
   - `docker compose logs -f canal-server`
   - Spring Boot 日志中的 `Canal 客户端消费异常` 或 `商户同步消息处理失败`
   - RabbitMQ 中的 `merchant.sync.queue`
