package com.example.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Sentinel 限流配置。
 *
 * <p>默认阈值只作为本地开发和首次启动的保护线，真实数值应在压测后根据 CPU、Redis 耗时、
 * MQ 堆积和接口 P95 延迟调整。</p>
 */
@Data
@ConfigurationProperties(prefix = "sentinel")
public class SentinelProperties {

    /** 是否在应用启动时加载默认限流规则。 */
    private boolean enabled = true;

    /** Dashboard 中展示的应用名。 */
    private String appName = "life-service-platform";

    /** Java 客户端上报给 Dashboard 的可访问地址，避免 Sentinel 自动选择 Docker/虚拟网卡。 */
    private String clientIp = "192.168.65.254";

    /** Sentinel Dashboard 地址，应用启动时写入系统属性供 Sentinel 客户端上报。 */
    private String dashboardServer = "localhost:8858";

    /** Sentinel 客户端本地通信端口，Dashboard 会通过该端口拉取资源信息。 */
    private String apiPort = "8719";

    /** 秒杀相关限流配置。 */
    private Seckill seckill = new Seckill();

    @Data
    public static class Seckill {
        /** 秒杀抢购入口资源的 QPS 阈值。 */
        private double grabQps = 200;
    }
}
