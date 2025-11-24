package com.example.coupon.infrastructure.mq;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    // Exchange names
    public static final String COUPON_EXCHANGE = "coupon-exchange";

    // Queue names
    public static final String COUPON_REDEMPTION_QUEUE = "coupon-redemption-queue";
    public static final String COUPON_REDEMPTION_FAILED_QUEUE = "coupon-redemption-failed-queue";

    // Routing keys
    public static final String COUPON_REDEMPTION_ROUTING_KEY = "coupon.redemption.success";
    public static final String COUPON_REDEMPTION_FAILED_ROUTING_KEY = "coupon.redemption.failed";

    // Dead letter exchange
    public static final String DEAD_LETTER_EXCHANGE = "dead-letter-exchange";
    public static final String DEAD_LETTER_QUEUE = "dead-letter-queue";
    public static final String DEAD_LETTER_ROUTING_KEY = "dead.letter";

    // Exchange configuration
    @Bean
    public DirectExchange couponExchange() {
        return ExchangeBuilder.directExchange(COUPON_EXCHANGE)
                .durable(true)
                .build();
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(DEAD_LETTER_EXCHANGE)
                .durable(true)
                .build();
    }

    // Queue configurations
    @Bean
    public Queue couponRedemptionQueue() {
        return QueueBuilder.durable(COUPON_REDEMPTION_QUEUE)
                .withArgument("x-dead-letter-exchange", DEAD_LETTER_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", DEAD_LETTER_ROUTING_KEY)
                .withArgument("x-message-ttl", 60000) // 60 seconds
                .build();
    }

    @Bean
    public Queue couponRedemptionFailedQueue() {
        return QueueBuilder.durable(COUPON_REDEMPTION_FAILED_QUEUE)
                .build();
    }

    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder.durable(DEAD_LETTER_QUEUE)
                .build();
    }

    // Binding configurations
    @Bean
    public Binding couponRedemptionBinding() {
        return BindingBuilder.bind(couponRedemptionQueue())
                .to(couponExchange())
                .with(COUPON_REDEMPTION_ROUTING_KEY);
    }

    @Bean
    public Binding couponRedemptionFailedBinding() {
        return BindingBuilder.bind(couponRedemptionFailedQueue())
                .to(couponExchange())
                .with(COUPON_REDEMPTION_FAILED_ROUTING_KEY);
    }

    @Bean
    public Binding deadLetterBinding() {
        return BindingBuilder.bind(deadLetterQueue())
                .to(deadLetterExchange())
                .with(DEAD_LETTER_ROUTING_KEY);
    }

    // Message converter
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    // Rabbit template configuration
    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(jsonMessageConverter());
        // Set confirm callback
        rabbitTemplate.setConfirmCallback((correlationData, ack, cause) -> {
            if (ack) {
                System.out.println("Message confirmed: " + correlationData);
            } else {
                System.err.println("Message failed to confirm: " + cause);
            }
        });
        return rabbitTemplate;
    }

    // Listener container factory
    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jsonMessageConverter());
        factory.setConcurrentConsumers(5);
        factory.setMaxConcurrentConsumers(10);
        factory.setPrefetchCount(1);
        return factory;
    }
}
