package com.saas.subscription.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "billing.exchange";

    // Published by this service
    public static final String SUBSCRIPTION_CREATED_ROUTING_KEY = "subscription.created";
    public static final String SUBSCRIPTION_ACTIVATED_ROUTING_KEY = "subscription.activated";
    public static final String SUBSCRIPTION_CANCELLED_ROUTING_KEY = "subscription.cancelled";

    // Consumed by this service (payment outcomes from payment-service)
    public static final String PAYMENT_SUCCEEDED_QUEUE = "payment.succeeded.queue";
    public static final String PAYMENT_SUCCEEDED_ROUTING_KEY = "payment.succeeded";

    public static final String PAYMENT_FAILED_QUEUE = "payment.failed.queue";
    public static final String PAYMENT_FAILED_ROUTING_KEY = "payment.failed";

    @Bean
    public TopicExchange exchange() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    public Queue paymentSucceededQueue() {
        return new Queue(PAYMENT_SUCCEEDED_QUEUE, true);
    }

    @Bean
    public Binding paymentSucceededBinding() {
        return BindingBuilder
                .bind(paymentSucceededQueue())
                .to(exchange())
                .with(PAYMENT_SUCCEEDED_ROUTING_KEY);
    }

    @Bean
    public Queue paymentFailedQueue() {
        return new Queue(PAYMENT_FAILED_QUEUE, true);
    }

    @Bean
    public Binding paymentFailedBinding() {
        return BindingBuilder
                .bind(paymentFailedQueue())
                .to(exchange())
                .with(PAYMENT_FAILED_ROUTING_KEY);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
