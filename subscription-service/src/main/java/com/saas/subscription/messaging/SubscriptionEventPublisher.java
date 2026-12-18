package com.saas.subscription.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.saas.common.event.SubscriptionActivatedEvent;
import com.saas.common.event.SubscriptionCancelledEvent;
import com.saas.common.event.SubscriptionCreatedEvent;
import com.saas.subscription.config.RabbitMQConfig;
import com.saas.subscription.entity.Subscription;
import com.saas.subscription.outbox.OutboxEvent;
import com.saas.subscription.outbox.OutboxRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * "Publishing" here means inserting an outbox row — when called inside a
 * @Transactional service method, the event commits atomically with the business
 * change (no dual-write). The OutboxRelay does the actual RabbitMQ send.
 * Method signatures are unchanged from the direct-publish days on purpose.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SubscriptionEventPublisher {

    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public void publishSubscriptionCreated(Subscription sub) {
        publishSubscriptionCreated(sub, sub.getAmount());
    }

    /**
     * Variant with an explicit charge amount — used by renewals, where the invoice
     * total is plan price ± any proration balance rather than the raw plan price.
     * billing-service invoices exactly the amount carried by this event.
     */
    public void publishSubscriptionCreated(Subscription sub, java.math.BigDecimal chargeAmount) {

        SubscriptionCreatedEvent event = SubscriptionCreatedEvent.builder()
                .subscriptionId(sub.getId())
                .tenantId(sub.getTenantId())
                .userId(sub.getUserId())
                .planId(sub.getPlanId())
                .amount(chargeAmount)
                .currency(sub.getCurrency())
                .build();

        enqueue(RabbitMQConfig.SUBSCRIPTION_CREATED_ROUTING_KEY, event);

        log.info("Outboxed SubscriptionCreatedEvent for subscription {}", sub.getId());
    }

    public void publishSubscriptionActivated(Subscription sub) {

        SubscriptionActivatedEvent event = SubscriptionActivatedEvent.builder()
                .subscriptionId(sub.getId())
                .tenantId(sub.getTenantId())
                .planId(sub.getPlanId())
                .currentPeriodEnd(sub.getCurrentPeriodEnd())
                .build();

        enqueue(RabbitMQConfig.SUBSCRIPTION_ACTIVATED_ROUTING_KEY, event);

        log.info("Outboxed SubscriptionActivatedEvent for subscription {}", sub.getId());
    }

    /**
     * Fired at the moment access actually ends (immediate cancel, period-end
     * expiry, or dunning give-up) — the signal a future email/entitlement
     * service would key off.
     */
    public void publishSubscriptionCancelled(Subscription sub) {

        SubscriptionCancelledEvent event = SubscriptionCancelledEvent.builder()
                .subscriptionId(sub.getId())
                .tenantId(sub.getTenantId())
                .planId(sub.getPlanId())
                .status(sub.getStatus().name())
                .accessEndsAt(sub.getCurrentPeriodEnd())
                .build();

        enqueue(RabbitMQConfig.SUBSCRIPTION_CANCELLED_ROUTING_KEY, event);

        log.info("Outboxed SubscriptionCancelledEvent for subscription {} ({})",
                sub.getId(), sub.getStatus());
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
            // Bubbling up rolls back the surrounding transaction — correct: if we
            // can't record the event, the state change must not happen either.
            throw new IllegalStateException(
                    "Could not serialize " + event.getClass().getSimpleName() + " for outbox", e);
        }
    }
}
