package com.saas.payment.gateway;

/**
 * Thrown for transient/technical gateway failures (network timeout, 5xx, etc.).
 * Being a RuntimeException, it propagates out of the listener and triggers the
 * bounded retry → DLQ path. A *business* decline is NOT this — that's a normal
 * DECLINED result, because retrying a refused card is pointless.
 */
public class PaymentGatewayException extends RuntimeException {

    public PaymentGatewayException(String message) {
        super(message);
    }

    public PaymentGatewayException(String message, Throwable cause) {
        super(message, cause);
    }
}
