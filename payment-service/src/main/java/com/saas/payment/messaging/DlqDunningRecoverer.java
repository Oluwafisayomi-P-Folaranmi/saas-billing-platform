package com.saas.payment.messaging;

import com.saas.common.event.InvoiceCreatedEvent;
import com.saas.payment.service.PaymentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.retry.RepublishMessageRecoverer;
import org.springframework.amqp.support.converter.MessageConverter;

/**
 * Runs when an invoice message has exhausted its in-process retries. The parent
 * class parks the message in the DLQ (with exception headers) for operator
 * inspection — kept as-is. On top of that, this recoverer closes the gap where a
 * TECHNICAL failure (gateway threw, e.g. provider outage) silently ended in the
 * DLQ while subscription-service kept re-invoicing forever: it marks the
 * transaction FAILED and publishes PaymentFailedEvent, so technical failures feed
 * the same dunning counter as business declines and hit the same attempt cap.
 */
@Slf4j
public class DlqDunningRecoverer extends RepublishMessageRecoverer {

    private final MessageConverter messageConverter;
    private final PaymentService paymentService;

    public DlqDunningRecoverer(RabbitTemplate rabbitTemplate,
                               String dlxExchange,
                               String dlqRoutingKey,
                               MessageConverter messageConverter,
                               PaymentService paymentService) {
        super(rabbitTemplate, dlxExchange, dlqRoutingKey);
        this.messageConverter = messageConverter;
        this.paymentService = paymentService;
    }

    @Override
    public void recover(Message message, Throwable cause) {

        // Park in the DLQ first — even if the dunning notification below fails,
        // the message (and its exception headers) is never lost.
        super.recover(message, cause);

        try {
            Object payload = messageConverter.fromMessage(message);
            if (payload instanceof InvoiceCreatedEvent event) {
                paymentService.recordTechnicalFailure(event, rootMessage(cause));
            } else {
                log.warn("DLQ'd message is not an InvoiceCreatedEvent ({}) — no dunning signal sent",
                        payload == null ? "null" : payload.getClass().getSimpleName());
            }
        } catch (Exception e) {
            // Never let a reporting problem take down the recoverer — the message
            // is already safe in the DLQ.
            log.error("Failed to record technical payment failure for dunning: {}",
                    e.getMessage(), e);
        }
    }

    /** The listener wraps the real exception — dig out the innermost message. */
    private String rootMessage(Throwable cause) {
        Throwable root = cause;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root.getMessage();
    }
}
