package com.saas.billing.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.saas.billing.config.RabbitMQConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Drains pending outbox rows to RabbitMQ in commit order. Halts the batch on a
 * publish failure (order preserved, retried next tick); marks publishedAt only
 * AFTER the publish → at-least-once, duplicates handled by idempotent consumers.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxRelay {

    private final OutboxRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    @Scheduled(fixedDelayString = "${outbox.relay.interval-ms:2000}")
    public void relay() {

        List<OutboxEvent> pending = outboxRepository.findTop50ByPublishedAtIsNullOrderByCreatedAtAsc();

        for (OutboxEvent row : pending) {
            try {
                Object event = objectMapper.readValue(
                        row.getPayload(), Class.forName(row.getEventType()));

                rabbitTemplate.convertAndSend(
                        RabbitMQConfig.EXCHANGE, row.getRoutingKey(), event);

                row.setPublishedAt(LocalDateTime.now());
                outboxRepository.save(row);

                log.info("Outbox relayed {} (routing key {})",
                        row.getEventType().substring(row.getEventType().lastIndexOf('.') + 1),
                        row.getRoutingKey());

            } catch (Exception e) {
                row.setAttempts(row.getAttempts() + 1);
                outboxRepository.save(row);
                log.error("Outbox publish failed for event {} (attempt {}) — halting batch "
                                + "to preserve order: {}",
                        row.getId(), row.getAttempts(), e.getMessage());
                return;
            }
        }
    }
}
