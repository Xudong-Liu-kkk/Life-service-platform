package com.example.canal;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Canal 客户端配置。
 */
@Data
@Component
@ConfigurationProperties(prefix = "canal")
public class CanalProperties {
    /** 是否启用 Canal 客户端。 */
    private boolean enabled = false;

    /** Canal 服务器地址。 */
    private String host = "127.0.0.1";

    /** Canal 服务器端口。 */
    private int port = 11111;

    /** Canal destination / instance 名称。 */
    private String destination = "example";

    /** Canal 认证用户名。 */
    private String username = "canal";

    /** Canal 认证密码。 */
    private String password = "canal";

    /** 订阅过滤规则。 */
    private String filter = "life_service_platform\\..*";

    /** 单批拉取条数。 */
    private int batchSize = 100;

    /** 拉空后休眠毫秒数。 */
    private long idleSleepMs = 1000L;

    /** 连接失败后重试休眠毫秒数。 */
    private long reconnectSleepMs = 5000L;
}
