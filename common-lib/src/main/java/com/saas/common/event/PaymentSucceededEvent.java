package com.saas.common.event;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Published by payment-service when a payment for an invoice succeeds.
 * Consumed by subscription-service to activate the subscription.
 */
@Data
@Builder
public class PaymentSucceededEvent {

    private UUID subscriptionId;
    private UUID invoiceId;
    private UUID userId;
    private BigDecimal amount;
    private String currency;
}
