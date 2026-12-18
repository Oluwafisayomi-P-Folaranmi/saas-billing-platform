package com.saas.payment.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import com.saas.payment.messaging.DlqDunningRecoverer;
import com.saas.payment.service.PaymentService;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;

@Configuration
public class RabbitMQConfig {

    public static final String QUEUE = "invoice.created.queue";
    public static final String EXCHANGE = "billing.exchange";
    public static final String ROUTING_KEY = "invoice.created";
    // Routing key payment-service publishes the payment-success outcome with;
    // subscription-service binds payment.succeeded.queue to this on billing.exchange.
    public static final String PAYMENT_SUCCEEDED_ROUTING_KEY = "payment.succeeded";
    // Payment did NOT go through (business decline / retries exhausted). subscription-service
    // binds payment.failed.queue to this → drives PAST_DUE + dunning.
    public static final String PAYMENT_FAILED_ROUTING_KEY = "payment.failed";
    // 🔥 DLQ CONSTANTS
    public static final String DLQ = "invoice.dlq.queue";
    public static final String DLX_EXCHANGE = "dlx.exchange";
    public static final String DLQ_ROUTING_KEY = "dlq.routing";

    @Bean
    public Queue deadLetterQueue() {
        return new Queue(DLQ, true);
    }

    @Bean
    public TopicExchange deadLetterExchange() {
        return new TopicExchange(DLX_EXCHANGE);
    }

    @Bean
    public Binding dlqBinding() {
        return BindingBuilder
                .bind(deadLetterQueue())
                .to(deadLetterExchange())
                .with(DLQ_ROUTING_KEY);
    }

    @Bean
    public Queue queue() {
        return QueueBuilder.durable(QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public TopicExchange exchange() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    public Binding binding(Queue queue, TopicExchange exchange) {
        return BindingBuilder
                .bind(queue)
                .to(exchange)
                .with(ROUTING_KEY);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public MessageRecoverer messageRecoverer(RabbitTemplate rabbitTemplate,
                                             MessageConverter jsonMessageConverter,
                                             PaymentService paymentService) {
        // After all retries are exhausted: park the message in invoice.dlq.queue
        // (with x-exception headers) AND report the invoice as a failed payment so
        // subscription-service's dunning counts technical failures too — without
        // this, a persistent gateway outage meant infinite re-invoicing.
        return new DlqDunningRecoverer(rabbitTemplate, DLX_EXCHANGE, DLQ_ROUTING_KEY,
                jsonMessageConverter, paymentService);
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            MessageConverter jsonMessageConverter,
            MessageRecoverer messageRecoverer) {

        SimpleRabbitListenerContainerFactory factory =
                new SimpleRabbitListenerContainerFactory();

        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jsonMessageConverter);

        // 🔁 Bounded retry (3 attempts, fixed 2s backoff). After the last attempt the
        // messageRecoverer runs and routes the message to the DLQ. Wiring the recoverer
        // into the advice chain is what makes the DLQ path explicit (vs. relying on the
        // queue's x-dead-letter-exchange to fire on a silent reject).
        factory.setAdviceChain(
                RetryInterceptorBuilder.stateless()
                        .maxAttempts(3)
                        .backOffOptions(2000, 1.0, 2000) // initial, multiplier, max → fixed 2s
                        .recoverer(messageRecoverer)
                        .build()
        );

        return factory;
    }
}