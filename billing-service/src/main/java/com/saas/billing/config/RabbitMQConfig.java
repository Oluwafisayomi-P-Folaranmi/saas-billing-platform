package com.saas.billing.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "billing.exchange";

    public static final String SUBSCRIPTION_QUEUE = "subscription.created.queue";

    public static final String SUBSCRIPTION_ROUTING_KEY = "subscription.created";
    // Routing key billing publishes invoice events with. The matching
    // invoice.created.queue (with its DLQ args) is owned/declared by payment-service,
    // the consumer — a producer must not redeclare a consumer's queue.
    public static final String INVOICE_ROUTING_KEY = "invoice.created";

    @Bean
    public TopicExchange exchange() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    public Queue subscriptionQueue() {
        return new Queue(SUBSCRIPTION_QUEUE);
    }

    @Bean
    public Binding subscriptionBinding() {
        return BindingBuilder
                .bind(subscriptionQueue())
                .to(exchange())
                .with(SUBSCRIPTION_ROUTING_KEY);
    }

    @Bean
    public MessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}