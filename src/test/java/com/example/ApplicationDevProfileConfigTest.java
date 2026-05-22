package com.example;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = ApplicationDevProfileConfigTest.EmptyConfig.class,
        initializers = ConfigDataApplicationContextInitializer.class)
@ActiveProfiles("dev")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ApplicationDevProfileConfigTest {

    @Autowired private Environment environment;

    @Test
    @DisplayName("开发环境配置从 application-dev.yml 加载并保留本地默认值")
    void devProfileLoadsDevConfiguration() {
        assertEquals("root", environment.getProperty("spring.datasource.username"));
        assertEquals("/dianping", environment.getProperty("spring.rabbitmq.virtual-host"));
        assertEquals("life_service_platform\\..*", environment.getProperty("canal.filter"));
        assertEquals("life-service-platform", environment.getProperty("sentinel.app-name"));
        assertEquals("192.168.76.166", environment.getProperty("sentinel.client-ip"));
        assertEquals("200", environment.getProperty("sentinel.seckill.grab-qps"));
        assertEquals("localhost:8858", environment.getProperty("sentinel.dashboard-server"));
        assertEquals("YourSecretKeyForJWT-MustBeAtLeast256BitsLong-ChangeInProduction",
                environment.getProperty("jwt.secret"));
    }

    @Configuration
    static class EmptyConfig {
    }
}
