package com.saas.billing.messaging;

import com.saas.billing.config.RabbitMQConfig;
import com.saas.common.event.SubscriptionCreatedEvent;
import com.saas.billing.service.InvoiceService;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class SubscriptionEventListener {

    private final InvoiceService invoiceService;

    @RabbitListener(queues = RabbitMQConfig.SUBSCRIPTION_QUEUE)
    public void handleSubscriptionCreated(SubscriptionCreatedEvent event){

        invoiceService.createInvoice(
                event.getUserId(),
                event.getSubscriptionId(),
                event.getAmount(),
                event.getCurrency(),
                LocalDateTime.now().plusDays(7)
        );
    }
}