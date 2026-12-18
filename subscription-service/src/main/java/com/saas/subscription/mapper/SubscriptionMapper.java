package com.saas.subscription.mapper;

import com.saas.subscription.dto.response.SubscriptionResponse;
import com.saas.subscription.entity.Subscription;

public class SubscriptionMapper {

    private SubscriptionMapper() {
    }

    public static SubscriptionResponse toResponse(Subscription s) {
        return SubscriptionResponse.builder()
                .id(s.getId())
                .tenantId(s.getTenantId())
                .userId(s.getUserId())
                .planId(s.getPlanId())
                .status(s.getStatus().name())
                .billingCycle(s.getBillingCycle())
                .amount(s.getAmount())
                .currency(s.getCurrency())
                .startDate(s.getStartDate())
                .currentPeriodStart(s.getCurrentPeriodStart())
                .currentPeriodEnd(s.getCurrentPeriodEnd())
                .nextBillingDate(s.getNextBillingDate())
                .cancelAtPeriodEnd(s.isCancelAtPeriodEnd())
                .prorationBalance(s.getProrationBalance())
                .build();
    }
}
