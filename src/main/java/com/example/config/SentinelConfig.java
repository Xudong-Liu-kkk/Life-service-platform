package com.example.config;

import com.alibaba.csp.sentinel.annotation.aspectj.SentinelResourceAspect;
import com.alibaba.csp.sentinel.slots.block.RuleConstant;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Sentinel 基础配置。
 *
 * <p>这里负责两件事：启用 @SentinelResource 注解切面，以及在本地启动时加载秒杀入口的默认
 * QPS 规则。后续压测或接入 Dashboard 后，只需要调配置或在 Dashboard 动态改规则。</p>
 */
@Configuration
@EnableConfigurationProperties(SentinelProperties.class)
public class SentinelConfig {

    public static final String SECKILL_GRAB_RESOURCE = "seckill:grab";

    private final SentinelProperties properties;

    public SentinelConfig(SentinelProperties properties) {
        this.properties = properties;
    }

    @Bean
    public SentinelResourceAspect sentinelResourceAspect() {
        return new SentinelResourceAspect();
    }

    @PostConstruct
    public void initSentinel() {
        // main 方法已提前写入系统属性；这里再按 Spring 配置补齐，便于测试或环境变量覆盖。
        System.setProperty("project.name", properties.getAppName());
        System.setProperty("csp.sentinel.heartbeat.client.ip", properties.getClientIp());
        System.setProperty("csp.sentinel.dashboard.server", properties.getDashboardServer());
        System.setProperty("csp.sentinel.api.port", properties.getApiPort());
        if (!properties.isEnabled()) {
            return;
        }
        loadSeckillGrabRule(properties.getSeckill().getGrabQps());
    }

    private void loadSeckillGrabRule(double qps) {
        FlowRule rule = new FlowRule();
        rule.setResource(SECKILL_GRAB_RESOURCE);
        rule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        rule.setCount(qps);
        rule.setLimitApp("default");
        FlowRuleManager.loadRules(List.of(rule));
    }
}
