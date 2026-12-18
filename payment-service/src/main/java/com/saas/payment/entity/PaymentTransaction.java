package com.saas.payment.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "payment_transactions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private UUID userId;
    private UUID invoiceId;
    // Snapshotted from the invoice so the confirmation path can rebuild
    // PaymentSucceededEvent from stored data alone — a future webhook only hands
    // us an invoice/gateway ref, not the original event.
    private UUID subscriptionId;

    private BigDecimal amount;
    private String currency;

    @Enumerated(EnumType.STRING)
    private PaymentStatus status;

    private String paymentMethod;

    private String gatewayTransactionId;

    private LocalDateTime createdAt;
}