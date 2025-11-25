package com.example.coupon.infrastructure.mq;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {
    public static final String COUPON_REDEMPTION_EXCHANGE = "coupon.redemption.exchange";
    public static final String COUPON_REDEMPTION_QUEUE = "coupon.redemption.queue";
    public static final String COUPON_REDEMPTION_ROUTING_KEY = "coupon.redemption.key";

    @Bean
    public DirectExchange couponRedemptionExchange() {
        return new DirectExchange(COUPON_REDEMPTION_EXCHANGE, true, false);
    }

    @Bean
    public Queue couponRedemptionQueue() {
        return QueueBuilder.durable(COUPON_REDEMPTION_QUEUE)
                .withArgument("x-dead-letter-exchange", COUPON_REDEMPTION_EXCHANGE + ".dlx")
                .withArgument("x-dead-letter-routing-key", COUPON_REDEMPTION_ROUTING_KEY + ".dlx")
                .build();
    }

    @Bean
    public Binding couponRedemptionBinding() {
        return BindingBuilder.bind(couponRedemptionQueue())
                .to(couponRedemptionExchange())
                .with(COUPON_REDEMPTION_ROUTING_KEY);
    }

    // 死信队列配置
    @Bean
    public DirectExchange couponRedemptionDlxExchange() {
        return new DirectExchange(COUPON_REDEMPTION_EXCHANGE + ".dlx", true, false);
    }

    @Bean
    public Queue couponRedemptionDlxQueue() {
        return QueueBuilder.durable(COUPON_REDEMPTION_QUEUE + ".dlx").build();
    }

    @Bean
    public Binding couponRedemptionDlxBinding() {
        return BindingBuilder.bind(couponRedemptionDlxQueue())
                .to(couponRedemptionDlxExchange())
                .with(COUPON_REDEMPTION_ROUTING_KEY + ".dlx");
    }
}