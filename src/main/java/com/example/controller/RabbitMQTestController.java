package com.example.controller;

import com.example.common.Result;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * RabbitMQ 连通性测试控制器 —— 验证后可删除
 */
@Profile("!test")
@RestController
@RequestMapping("/api/mq")
public class RabbitMQTestController {

    @Autowired
    private RabbitTemplate rabbitTemplate;

    /** 最近收到的测试消息（内存中暂存） */
    private final ConcurrentLinkedQueue<Map<String, Object>> receivedMessages = new ConcurrentLinkedQueue<>();

    /** 发送测试消息 */
    @PostMapping("/send")
    public Result<?> send(@RequestParam(defaultValue = "Hello RabbitMQ") String msg) {
        Map<String, Object> payload = Map.of(
                "message", msg,
                "timestamp", LocalDateTime.now().toString()
        );
        rabbitTemplate.convertAndSend("test.queue", payload);
        return Result.ok("消息已发送", payload);
    }

    /** 查看收到的消息（由监听器存入） */
    @GetMapping("/received")
    public Result<?> received() {
        return Result.ok(receivedMessages.stream().toList());
    }

    /** 供 @RabbitListener 回调存入消息 */
    public void addReceived(Map<String, Object> msg) {
        receivedMessages.add(msg);
        // 只保留最近 10 条
        while (receivedMessages.size() > 10) {
            receivedMessages.poll();
        }
    }
}
