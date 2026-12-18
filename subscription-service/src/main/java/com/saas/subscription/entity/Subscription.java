package com.saas.subscription.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "subscriptions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Subscription {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(nullable = false)
    private UUID tenantId;   // owner — the company that subscribes

    @Column(nullable = false)
    private UUID userId;     // actor who initiated the subscription

    @Column(nullable = false)
    private UUID planId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SubscriptionStatus status;

    @Column(nullable = false)
    private String billingCycle;   // MONTHLY / YEARLY (snapshot from plan)

    @Column(nullable = false)
    private BigDecimal amount;     // price snapshot at subscribe time

    @Column(nullable = false)
    private String currency;

    private LocalDateTime startDate;

    // The window entitlement reads to decide "valid until".
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;

    private LocalDateTime nextBillingDate;

    // The invoice whose payment opened the current period. Idempotency for
    // activation/renewal keys on this: a re-delivered payment event carries an
    // invoiceId we've already applied → no-op; a renewal carries a NEW one → advance.
    private UUID lastPaidInvoiceId;

    // Same idea for the failure side — dedupes a re-delivered PaymentFailedEvent so
    // we don't double-count a dunning attempt.
    private UUID lastFailedInvoiceId;

    // How many times the CURRENT unpaid renewal has been attempted. Reset to 0 on a
    // successful payment; drives the dunning cap.
    private int paymentAttempts;

    private boolean cancelAtPeriodEnd;

    // Signed proration carry-over from mid-cycle plan changes. Positive = customer
    // owes extra (upgrade), negative = credit (downgrade). Settled into the NEXT
    // renewal invoice (charge = amount + balance, floored at 0) and cleared on
    // payment success; leftover credit carries forward. Null on legacy rows = 0.
    private BigDecimal prorationBalance;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
