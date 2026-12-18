package com.saas.payment.gateway;

/**
 * The port. Every payment provider (mock today, Stripe/Razorpay tomorrow) is an
 * adapter behind this one method. The rest of the service depends only on this
 * interface, so swapping providers is a new class + a config flip — not surgery.
 */
public interface PaymentGateway {

    /**
     * Start a payment. May complete synchronously (mock) or hand off to a hosted
     * flow whose result arrives later via webhook (real gateway).
     *
     * @throws PaymentGatewayException on a transient/technical failure that should
     *                                 be retried (propagates to the retry/DLQ path).
     */
    PaymentInitiationResult initiate(PaymentContext context);
}
