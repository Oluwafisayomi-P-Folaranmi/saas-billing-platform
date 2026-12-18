package com.saas.payment.gateway;

import lombok.Builder;
import lombok.Getter;

/**
 * The outcome of asking a gateway to start a payment.
 *
 * The three statuses are what make this abstraction survive the jump from a
 * synchronous mock to an asynchronous real gateway:
 *
 *  - COMPLETED             → money captured now, confirm immediately (mock, or a
 *                            rare instant-capture). Downstream fires right away.
 *  - REQUIRES_CONFIRMATION → gateway took over; the user must pay on the hosted
 *                            page and the real outcome arrives later via webhook.
 *                            The transaction stays PENDING until then.
 *  - DECLINED              → a business decline (e.g. card refused). Terminal —
 *                            retrying won't help, so we do NOT throw.
 *
 * A *technical* failure (timeout, 5xx) is NOT modelled here — the adapter throws
 * {@link PaymentGatewayException} so the existing retry/DLQ machinery handles it.
 */
@Getter
@Builder
public class PaymentInitiationResult {

    public enum Status {
        COMPLETED,
        REQUIRES_CONFIRMATION,
        DECLINED
    }

    private final Status status;

    /** Gateway's own id for this charge/session (e.g. Stripe pi_..., or a mock ref). */
    private final String gatewayReference;

    /** Where to send the user to pay. Null unless REQUIRES_CONFIRMATION. */
    private final String redirectUrl;

    /** Human-readable reason. Set when DECLINED. */
    private final String declineReason;

    public static PaymentInitiationResult completed(String gatewayReference) {
        return PaymentInitiationResult.builder()
                .status(Status.COMPLETED)
                .gatewayReference(gatewayReference)
                .build();
    }

    public static PaymentInitiationResult requiresConfirmation(String gatewayReference, String redirectUrl) {
        return PaymentInitiationResult.builder()
                .status(Status.REQUIRES_CONFIRMATION)
                .gatewayReference(gatewayReference)
                .redirectUrl(redirectUrl)
                .build();
    }

    public static PaymentInitiationResult declined(String declineReason) {
        return PaymentInitiationResult.builder()
                .status(Status.DECLINED)
                .declineReason(declineReason)
                .build();
    }
}
