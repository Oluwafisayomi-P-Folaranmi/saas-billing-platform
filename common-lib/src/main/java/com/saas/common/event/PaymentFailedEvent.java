package com.saas.common.event;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Published by payment-service when a payment for an invoice does NOT succeed —
 * a business decline, or a technical failure that exhausted its retries.
 * Consumed by subscription-service to drive the subscription into PAST_DUE and
 * start the dunning (retry) cycle.
 */
@Data
@Builder
public class PaymentFailedEvent {

    private UUID subscriptionId;
    private UUID invoiceId;
    private UUID userId;
    private BigDecimal amount;
    private String currency;
    private String reason;
}
