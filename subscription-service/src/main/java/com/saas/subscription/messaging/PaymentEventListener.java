package com.saas.subscription.messaging;

import com.saas.common.event.PaymentFailedEvent;
import com.saas.common.event.PaymentSucceededEvent;
import com.saas.subscription.config.RabbitMQConfig;
import com.saas.subscription.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentEventListener {

    private final SubscriptionService subscriptionService;

    @RabbitListener(queues = RabbitMQConfig.PAYMENT_SUCCEEDED_QUEUE)
    public void handlePaymentSucceeded(PaymentSucceededEvent event) {

        log.info("Received PaymentSucceededEvent for subscription {} (invoice {})",
                event.getSubscriptionId(), event.getInvoiceId());

        subscriptionService.activate(event.getSubscriptionId(), event.getInvoiceId());
    }

    @RabbitListener(queues = RabbitMQConfig.PAYMENT_FAILED_QUEUE)
    public void handlePaymentFailed(PaymentFailedEvent event) {

        log.info("Received PaymentFailedEvent for subscription {} (invoice {}, reason: {})",
                event.getSubscriptionId(), event.getInvoiceId(), event.getReason());

        subscriptionService.handlePaymentFailure(
                event.getSubscriptionId(), event.getInvoiceId(), event.getReason());
    }
}
