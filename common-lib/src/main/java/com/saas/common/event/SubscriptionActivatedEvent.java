package com.saas.common.event;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Published by subscription-service when a subscription becomes ACTIVE.
 * Consumed (later) by an entitlement layer to grant the tenant access.
 */
@Data
@Builder
public class SubscriptionActivatedEvent {

    private UUID subscriptionId;
    private UUID tenantId;
    private UUID planId;
    private LocalDateTime currentPeriodEnd;
}
