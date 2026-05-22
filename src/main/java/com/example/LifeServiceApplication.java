package com.example;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 生活服务平台——启动类
 */
@SpringBootApplication
public class LifeServiceApplication {

    private static final String DOCKER_HOST_GATEWAY = "192.168.65.254";

    public static void main(String[] args) {
        // Sentinel transport 初始化很早，客户端地址必须在 Spring Bean 创建前写入，避免自动选到 Docker/虚拟网卡 IP。
        System.setProperty("csp.sentinel.heartbeat.client.ip",
                System.getenv().getOrDefault("SENTINEL_CLIENT_IP", DOCKER_HOST_GATEWAY));
        System.setProperty("csp.sentinel.dashboard.server",
                System.getenv().getOrDefault("SENTINEL_DASHBOARD_SERVER", "localhost:8858"));
        System.setProperty("csp.sentinel.api.port",
                System.getenv().getOrDefault("SENTINEL_API_PORT", "8719"));
        System.setProperty("project.name",
                System.getenv().getOrDefault("SENTINEL_APP_NAME", "life-service-platform"));
        SpringApplication.run(LifeServiceApplication.class, args);
    }
}
