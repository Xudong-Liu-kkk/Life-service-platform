package com.example.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * RabbitMQ 配置 —— 消息队列、交换机、JSON 序列化
 * 测试环境不加载（H2 无需 MQ）
 */
@Profile("!test")
@Configuration
public class RabbitMQConfig {

    // ==================== 秒杀相关队列/交换机 ====================

    /** 秒杀交换机 */
    public static final String SECKILL_EXCHANGE = "seckill.exchange";

    /** 秒杀下单队列 */
    public static final String SECKILL_ORDER_QUEUE = "seckill.order.queue";

    /** 秒杀下单路由键 */
    public static final String SECKILL_ORDER_ROUTING_KEY = "seckill.order";

    /** 订单超时延迟队列 */
    public static final String SECKILL_ORDER_DELAY_QUEUE = "seckill.order.delay.queue";

    /** 订单超时延迟路由键 */
    public static final String SECKILL_ORDER_DELAY_ROUTING_KEY = "seckill.order.delay";

    /** 订单超时死信交换机 */
    public static final String SECKILL_ORDER_DLX_EXCHANGE = "seckill.order.dlx.exchange";

    /** 订单超时消费队列 */
    public static final String SECKILL_ORDER_TIMEOUT_QUEUE = "seckill.order.timeout.queue";

    /** 订单超时死信路由键 */
    public static final String SECKILL_ORDER_TIMEOUT_ROUTING_KEY = "seckill.order.timeout";

    /** 待支付订单有效期：15 分钟 */
    public static final int SECKILL_ORDER_PAY_TTL_MS = 15 * 60 * 1000;

    /** 测试队列 */
    public static final String TEST_QUEUE = "test.queue";

    // ==================== Bean 定义 ====================

    /** 消息转换器 —— 使用 JSON 序列化 */
    @Bean
    public Jackson2JsonMessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    /** 配置 RabbitTemplate */
    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                         Jackson2JsonMessageConverter converter) {
        RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(converter);
        return rabbitTemplate;
    }

    /** 测试队列 */
    @Bean
    public Queue testQueue() {
        return QueueBuilder.durable(TEST_QUEUE).build();
    }

    /** 秒杀交换机（直连） */
    @Bean
    public DirectExchange seckillExchange() {
        return new DirectExchange(SECKILL_EXCHANGE, true, false);
    }

    /** 秒杀下单队列 */
    @Bean
    public Queue seckillOrderQueue() {
        return QueueBuilder.durable(SECKILL_ORDER_QUEUE).build();
    }

    /** 秒杀下单队列绑定交换机 */
    @Bean
    public Binding seckillOrderBinding() {
        return BindingBuilder.bind(seckillOrderQueue())
                .to(seckillExchange())
                .with(SECKILL_ORDER_ROUTING_KEY);
    }

    /** 订单超时死信交换机 */
    @Bean
    public DirectExchange seckillOrderDlxExchange() {
        return new DirectExchange(SECKILL_ORDER_DLX_EXCHANGE, true, false);
    }

    /** 订单超时延迟队列：消息过期后投递到死信交换机 */
    @Bean
    public Queue seckillOrderDelayQueue() {
        return QueueBuilder.durable(SECKILL_ORDER_DELAY_QUEUE)
                .ttl(SECKILL_ORDER_PAY_TTL_MS)
                .deadLetterExchange(SECKILL_ORDER_DLX_EXCHANGE)
                .deadLetterRoutingKey(SECKILL_ORDER_TIMEOUT_ROUTING_KEY)
                .build();
    }

    /** 订单超时延迟队列绑定秒杀交换机 */
    @Bean
    public Binding seckillOrderDelayBinding() {
        return BindingBuilder.bind(seckillOrderDelayQueue())
                .to(seckillExchange())
                .with(SECKILL_ORDER_DELAY_ROUTING_KEY);
    }

    /** 订单超时消费队列 */
    @Bean
    public Queue seckillOrderTimeoutQueue() {
        return QueueBuilder.durable(SECKILL_ORDER_TIMEOUT_QUEUE).build();
    }

    /** 订单超时消费队列绑定死信交换机 */
    @Bean
    public Binding seckillOrderTimeoutBinding() {
        return BindingBuilder.bind(seckillOrderTimeoutQueue())
                .to(seckillOrderDlxExchange())
                .with(SECKILL_ORDER_TIMEOUT_ROUTING_KEY);
    }
}
