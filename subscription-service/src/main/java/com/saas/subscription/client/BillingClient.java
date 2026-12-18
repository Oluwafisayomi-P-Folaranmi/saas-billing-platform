package com.saas.subscription.client;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class BillingClient {

    private final RestClient billingRestClient;

    public PlanDto getPlan(UUID planId) {
        return billingRestClient.get()
                .uri("/api/plans/{id}", planId)
                .retrieve()
                .body(PlanDto.class);
    }
}
