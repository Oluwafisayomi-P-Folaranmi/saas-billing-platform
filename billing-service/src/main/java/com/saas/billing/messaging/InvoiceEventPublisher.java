package com.saas.billing.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.saas.billing.config.RabbitMQConfig;
import com.saas.billing.entity.Invoice;
import com.saas.billing.outbox.OutboxEvent;
import com.saas.billing.outbox.OutboxRepository;
import com.saas.common.event.InvoiceCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * "Publishing" = inserting an outbox row; committed atomically with the invoice
 * save (same transaction). The OutboxRelay does the actual RabbitMQ send.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InvoiceEventPublisher {

    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public void publishInvoiceCreated(Invoice invoice){

        InvoiceCreatedEvent event = InvoiceCreatedEvent.builder()
                .invoiceId(invoice.getId())
                .userId(invoice.getUserId())
                .subscriptionId(invoice.getSubscriptionId())
                .amount(invoice.getAmount())
                .currency(invoice.getCurrency())
                .build();

        try {
            outboxRepository.save(OutboxEvent.builder()
                    .routingKey(RabbitMQConfig.INVOICE_ROUTING_KEY)
                    .eventType(event.getClass().getName())
                    .payload(objectMapper.writeValueAsString(event))
                    .createdAt(LocalDateTime.now())
                    .build());
        } catch (JsonProcessingException e) {
            // Rolls back the invoice save too — no invoice without its event.
            throw new IllegalStateException("Could not serialize InvoiceCreatedEvent for outbox", e);
        }

        log.info("Outboxed InvoiceCreatedEvent for invoice {}", invoice.getId());
    }
}
