package com.saas.payment.gateway;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * In-process fake gateway. Active by default (and whenever
 * {@code payment.gateway=mock}); a real adapter would use
 * {@code havingValue = "stripe"} etc., so production cutover is a property flip.
 *
 * {@code payment.gateway.mock.mode} lets you drive every branch without touching
 * code:
 *   success → COMPLETED (the happy path)
 *   decline → DECLINED (terminal business decline, no retry)
 *   error   → throws → retry → DLQ (transient/technical failure)
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "payment.gateway", havingValue = "mock", matchIfMissing = true)
public class MockPaymentGateway implements PaymentGateway {

    @Value("${payment.gateway.mock.mode:success}")
    private String mode;

    @Override
    public PaymentInitiationResult initiate(PaymentContext ctx) {

        log.info("[MOCK] initiating payment — invoice={} amount={} {} (mode={})",
                ctx.getInvoiceId(), ctx.getAmount(), ctx.getCurrency(), mode);

        String reference = "MOCK_TXN_" + System.currentTimeMillis();

        switch (mode == null ? "success" : mode.toLowerCase()) {
            case "decline":
                return PaymentInitiationResult.declined("mock decline");
            case "error":
                throw new PaymentGatewayException("mock technical failure");
            default:
                return PaymentInitiationResult.completed(reference);
        }
    }
}
