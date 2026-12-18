package com.saas.payment.service;

import com.saas.common.event.InvoiceCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentConsumer {

    private final PaymentService paymentService;

    @RabbitListener(
            queues = "invoice.created.queue",
            containerFactory = "rabbitListenerContainerFactory"
    )

    public void handleInvoiceCreated(InvoiceCreatedEvent event) {

        log.info("Received invoice event: {}", event);

        paymentService.processInvoice(event);
    }
}