package com.saas.subscription.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class SubscriptionResponse {

    private UUID id;
    private UUID tenantId;
    private UUID userId;
    private UUID planId;
    private String status;
    private String billingCycle;
    private BigDecimal amount;
    private String currency;
    private LocalDateTime startDate;
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private LocalDateTime nextBillingDate;
    private boolean cancelAtPeriodEnd;
    private BigDecimal prorationBalance;
}
