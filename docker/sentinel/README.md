# Sentinel Dashboard 部署说明

项目使用 Sentinel 保护秒杀入口 `POST /api/seckill/{couponId}/grab`。

## 启动 Dashboard

```powershell
docker compose -f docker/sentinel/docker-compose.yml up -d
```

浏览器访问：

```text
http://localhost:8858
```

默认账号密码通常为：

```text
sentinel / sentinel
```

## 应用侧配置

后端启动后会把自己注册到 Dashboard，默认配置在 `application.yml`：

```yaml
sentinel:
  enabled: true
  app-name: life-service-platform
  client-ip: 192.168.65.254
  dashboard-server: localhost:8858
  api-port: 8719
  seckill:
    grab-qps: 200
```

秒杀入口资源名：

```text
seckill:grab
```

## 为什么先做接口级 QPS 限流

秒杀请求进入服务后会访问 Redis 并发送 MQ，所以限流放在 Controller 入口处，能在最前面拒绝超出系统承载能力的请求，避免把瞬时流量继续压到 Redis 和 RabbitMQ。

当前 `200 QPS` 是本地默认保护值。正式写简历或做压测时，应根据真实压测结果调整，例如观察：

- 应用 CPU
- Redis Lua 执行耗时
- RabbitMQ 发布耗时和队列堆积
- 秒杀接口平均响应时间、P95、P99
- 错误率

压测后建议把阈值设置在稳定承载能力的 `60%~80%`。

## Docker Dashboard 下的客户端 IP

Dashboard 运行在 Docker 容器中时，页面里可能会看到 `172.x.x.x` 这样的 Docker 网段地址。
为了避免 Sentinel 客户端自动选到 Docker/虚拟网卡，后端明确配置了：

```yaml
sentinel:
  client-ip: 192.168.65.254
```

这个地址是宿主机局域网 IP，Dashboard 会用它访问后端 Sentinel 客户端的 `8719` 端口。
