package com.example.listener;

import com.example.controller.RabbitMQTestController;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 测试消息监听器 —— 验证 RabbitMQ 消费正常
 */
@Profile("!test")
@Component
public class TestMessageListener {

    @Autowired
    private RabbitMQTestController testController;

    /** 监听测试队列，收到消息后存入控制器供查询 */
    @RabbitListener(queues = "test.queue")
    public void handleTestMessage(Map<String, Object> message) {
        System.out.println("[MQ 测试] 收到消息: " + message);
        testController.addReceived(message);
    }
}
