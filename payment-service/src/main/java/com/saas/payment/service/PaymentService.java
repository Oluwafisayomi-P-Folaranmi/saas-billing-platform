package com.saas.payment.service;

import com.saas.common.event.InvoiceCreatedEvent;
import com.saas.payment.dto.request.CreatePaymentRequest;
import com.saas.payment.dto.response.PaymentResponse;
import com.saas.payment.entity.PaymentStatus;
import com.saas.payment.entity.PaymentTransaction;
import com.saas.payment.gateway.PaymentContext;
import com.saas.payment.gateway.PaymentGateway;
import com.saas.payment.gateway.PaymentInitiationResult;
import com.saas.payment.messaging.PaymentEventPublisher;
import com.saas.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentEventPublisher paymentEventPublisher;
    // The port. Which adapter gets injected is decided by the `payment.gateway`
    // property — mock today, a real gateway later, with no change here.
    private final PaymentGateway paymentGateway;

    public PaymentResponse createPayment(CreatePaymentRequest request) {

        // Step 1: Create transaction (PENDING)
        PaymentTransaction transaction = PaymentTransaction.builder()
                .userId(request.getUserId())
                .invoiceId(request.getInvoiceId())
                .amount(request.getAmount())
                .currency(request.getCurrency())
                .paymentMethod(request.getPaymentMethod())
                .status(PaymentStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .build();

        paymentRepository.save(transaction);

        // Step 2: Simulate payment success
        transaction.setStatus(PaymentStatus.SUCCESS);
        transaction.setGatewayTransactionId("TXN_" + System.currentTimeMillis());

        paymentRepository.save(transaction);

        // Step 3: Return response
        return PaymentResponse.builder()
                .paymentId(transaction.getId())
                .status(transaction.getStatus().name())
                .message("Payment successful")
                .build();
    }

    /**
     * Consume an invoice and drive it through the gateway port. Idempotent:
     * at-least-once delivery + retries mean the same invoice can arrive more than
     * once, so one invoice = one row and an already-SUCCESS invoice is a no-op.
     */
    // Note: the gateway call happens inside this transaction — fine for the mock;
    // with a real (slow, remote) gateway you'd split state writes from the call.
    @Transactional
    public void processInvoice(InvoiceCreatedEvent event) {

        PaymentTransaction transaction = paymentRepository.findByInvoiceId(event.getInvoiceId());

        if (transaction != null && transaction.getStatus() == PaymentStatus.SUCCESS) {
            log.info("⏭ Payment already SUCCESS for invoice {} (idempotent skip)", event.getInvoiceId());
            return;
        }

        if (transaction == null) {
            transaction = PaymentTransaction.builder()
                    .userId(event.getUserId())
                    .invoiceId(event.getInvoiceId())
                    .subscriptionId(event.getSubscriptionId())
                    .amount(event.getAmount())
                    .currency(event.getCurrency())
                    .createdAt(LocalDateTime.now())
                    .build();
        }

        // Reuse the existing row on a retry instead of inserting a new one.
        transaction.setStatus(PaymentStatus.PENDING);
        paymentRepository.save(transaction);

        PaymentContext context = PaymentContext.builder()
                .invoiceId(event.getInvoiceId())
                .userId(event.getUserId())
                .amount(event.getAmount())
                .currency(event.getCurrency())
                .build();

        // A technical failure throws PaymentGatewayException here → propagates out
        // of the listener → bounded retry → DLQ. Business outcomes come back as a result.
        PaymentInitiationResult result = paymentGateway.initiate(context);

        switch (result.getStatus()) {
            case COMPLETED ->
                // Money captured synchronously (mock). Confirm now.
                    confirmPayment(transaction, result.getGatewayReference());

            case REQUIRES_CONFIRMATION -> {
                // Real gateway: user pays on the hosted page; outcome arrives later
                // via webhook. Stay PENDING, remember the reference to correlate.
                transaction.setGatewayTransactionId(result.getGatewayReference());
                paymentRepository.save(transaction);
                log.info("Payment for invoice {} awaiting confirmation (redirect: {})",
                        event.getInvoiceId(), result.getRedirectUrl());
            }

            case DECLINED -> {
                // Terminal business decline — retrying a refused card is pointless,
                // so we record FAILED and do NOT throw. Instead we tell
                // subscription-service so it can go PAST_DUE and run its own dunning.
                transaction.setStatus(PaymentStatus.FAILED);
                paymentRepository.save(transaction);
                log.warn("Payment DECLINED for invoice {}: {}",
                        event.getInvoiceId(), result.getDeclineReason());
                paymentEventPublisher.publishPaymentFailed(transaction, result.getDeclineReason());
            }
        }
    }

    /**
     * Called by the DLQ recoverer once a technical failure has exhausted its
     * in-process retries. The fast retry loop (3 × 2s) handles transient blips;
     * landing here means the problem is persistent, so it must count as ONE
     * dunning attempt — otherwise subscription-service would re-invoice forever
     * with nothing incrementing its attempt counter.
     */
    @Transactional
    public void recordTechnicalFailure(InvoiceCreatedEvent event, String cause) {

        PaymentTransaction transaction = paymentRepository.findByInvoiceId(event.getInvoiceId());

        if (transaction != null && transaction.getStatus() == PaymentStatus.SUCCESS) {
            // Paranoia: a stale redelivery for an invoice that has since been paid.
            log.info("⏭ Invoice {} already SUCCESS — ignoring late technical failure",
                    event.getInvoiceId());
            return;
        }

        if (transaction == null) {
            // Possible if the failure happened before the PENDING save committed.
            transaction = PaymentTransaction.builder()
                    .userId(event.getUserId())
                    .invoiceId(event.getInvoiceId())
                    .subscriptionId(event.getSubscriptionId())
                    .amount(event.getAmount())
                    .currency(event.getCurrency())
                    .createdAt(LocalDateTime.now())
                    .build();
        }

        transaction.setStatus(PaymentStatus.FAILED);
        paymentRepository.save(transaction);

        String reason = "technical failure: " + cause;
        log.warn("Payment for invoice {} FAILED after exhausting retries ({})",
                event.getInvoiceId(), reason);

        paymentEventPublisher.publishPaymentFailed(transaction, reason);
    }

    /**
     * Finalise a successful payment: mark SUCCESS and tell subscription-service to
     * activate. Deliberately independent of {@link InvoiceCreatedEvent} — it works
     * from stored transaction data alone, so a future webhook controller can call
     * this exact method after verifying the gateway callback. Idempotent.
     */
    @Transactional
    public void confirmPayment(PaymentTransaction transaction, String gatewayReference) {

        if (transaction.getStatus() == PaymentStatus.SUCCESS) {
            log.info("⏭ Invoice {} already confirmed (idempotent skip)", transaction.getInvoiceId());
            return;
        }

        transaction.setStatus(PaymentStatus.SUCCESS);
        transaction.setGatewayTransactionId(gatewayReference);
        paymentRepository.save(transaction);

        log.info("✅ Payment SUCCESS for invoice {}", transaction.getInvoiceId());

        // Tell subscription-service to activate the subscription.
        paymentEventPublisher.publishPaymentSucceeded(transaction);
    }

    public PaymentTransaction getByInvoiceId(UUID invoiceId) {
        return paymentRepository.findByInvoiceId(invoiceId);
    }

    public List<PaymentTransaction> getByUserId(UUID userId) {
        return paymentRepository.findByUserId(userId);
    }
}