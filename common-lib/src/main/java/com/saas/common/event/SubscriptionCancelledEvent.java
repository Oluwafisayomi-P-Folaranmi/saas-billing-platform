package com.saas.common.event;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Published when a subscription's access actually ends — immediate cancellation,
 * a scheduled cancel-at-period-end expiring, or the dunning cap being reached.
 * NOT published when the user merely schedules a cancellation (the subscription
 * is still live at that point).
 */
@Data
@Builder
public class SubscriptionCancelledEvent {

    private UUID subscriptionId;
    private UUID tenantId;
    private UUID planId;

    // CANCELLED (we/user terminated) or EXPIRED (paid period ran out by choice).
    private String status;

    // When access ends. In the past for immediate cancels; equals the old
    // currentPeriodEnd for a period-end expiry.
    private LocalDateTime accessEndsAt;
}