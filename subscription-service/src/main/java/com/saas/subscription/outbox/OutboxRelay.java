package com.saas.subscription.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.saas.subscription.config.RabbitMQConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * The other half of the outbox: a heartbeat that drains pending rows to
 * RabbitMQ. Deliberately dumb — no business logic, just "read, publish, mark".
 *
 * On a publish failure it stops the batch instead of skipping ahead, so events
 * always leave in commit order; the next tick retries. Combined with marking
 * publishedAt only AFTER the publish, delivery is at-least-once — duplicates
 * are the consumers' (already solved) problem, lost events are nobody's.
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
                return; // retry from this row next tick
            }
        }
    }
}
