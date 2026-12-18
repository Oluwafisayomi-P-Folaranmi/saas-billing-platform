package com.saas.payment.outbox;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * One event waiting to be published to RabbitMQ. Written in the SAME database
 * transaction as the business change it announces — that single commit is what
 * kills the dual-write problem: state change and event now succeed or fail
 * together. The {@link OutboxRelay} publishes rows where publishedAt is null.
 */
@Entity
@Table(name = "outbox_events")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OutboxEvent {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(nullable = false)
    private String routingKey;

    // Fully-qualified event class name — the relay rehydrates the JSON into this
    // type so the message goes out exactly as a direct convertAndSend would have.
    @Column(nullable = false)
    private String eventType;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    // Null = still pending. Set only after a successful publish → at-least-once.
    private LocalDateTime publishedAt;

    private int attempts;
}
