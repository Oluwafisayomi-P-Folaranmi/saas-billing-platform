package com.saas.payment.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.saas.common.event.PaymentFailedEvent;
import com.saas.common.event.PaymentSucceededEvent;
import com.saas.payment.config.RabbitMQConfig;
import com.saas.payment.entity.PaymentTransaction;
import com.saas.payment.outbox.OutboxEvent;
import com.saas.payment.outbox.OutboxRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * "Publishing" = inserting an outbox row; committed atomically with the payment
 * transaction update (same DB transaction). The OutboxRelay does the actual send.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentEventPublisher {

    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    /**
     * Built from the persisted transaction rather than the incoming invoice event,
     * so the confirmation path is identical whether it was triggered synchronously
     * (mock) or by a future webhook that only carries a gateway reference.
     */
    public void publishPaymentSucceeded(PaymentTransaction transaction) {

        PaymentSucceededEvent event = PaymentSucceededEvent.builder()
                .subscriptionId(transaction.getSubscriptionId())
                .invoiceId(transaction.getInvoiceId())
                .userId(transaction.getUserId())
                .amount(transaction.getAmount())
                .currency(transaction.getCurrency())
                .build();

        enqueue(RabbitMQConfig.PAYMENT_SUCCEEDED_ROUTING_KEY, event);

        log.info("Outboxed PaymentSucceededEvent for invoice {} / subscription {}",
                transaction.getInvoiceId(), transaction.getSubscriptionId());
    }

    /**
     * Announce a failed payment so subscription-service can move the subscription to
     * PAST_DUE and begin dunning. Built from the stored transaction, same as the
     * success path, so a future webhook-driven decline can reuse it.
     */
    public void publishPaymentFailed(PaymentTransaction transaction, String reason) {

        PaymentFailedEvent event = PaymentFailedEvent.builder()
                .subscriptionId(transaction.getSubscriptionId())
                .invoiceId(transaction.getInvoiceId())
                .userId(transaction.getUserId())
                .amount(transaction.getAmount())
                .currency(transaction.getCurrency())
                .reason(reason)
                .build();

        enqueue(RabbitMQConfig.PAYMENT_FAILED_ROUTING_KEY, event);

        log.info("Outboxed PaymentFailedEvent for invoice {} / subscription {} (reason: {})",
                transaction.getInvoiceId(), transaction.getSubscriptionId(), reason);
    }

    private void enqueue(String routingKey, Object event) {
        try {
            outboxRepository.save(OutboxEvent.builder()
                    .routingKey(routingKey)
                    .eventType(event.getClass().getName())
                    .payload(objectMapper.writeValueAsString(event))
                    .createdAt(LocalDateTime.now())
                    .build());
        } catch (JsonProcessingException e) {
            // Rolls back the surrounding transaction — no state change without its event.
            throw new IllegalStateException(
                    "Could not serialize " + event.getClass().getSimpleName() + " for outbox", e);
        }
    }
}
