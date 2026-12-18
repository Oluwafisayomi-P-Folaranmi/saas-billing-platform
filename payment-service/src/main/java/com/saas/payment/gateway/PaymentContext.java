package com.saas.payment.gateway;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Everything a gateway needs to start a charge, in gateway-neutral terms.
 * No Stripe/Razorpay types leak past this boundary — that's what keeps the
 * adapters swappable.
 */
@Getter
@Builder
public class PaymentContext {

    private final UUID invoiceId;
    private final UUID userId;
    private final BigDecimal amount;
    private final String currency;
}
