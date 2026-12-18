package com.saas.subscription.client;

import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Shape of billing-service's GET /api/plans/{id} response, as consumed here.
 */
@Data
public class PlanDto {

    private UUID id;
    private String name;
    private BigDecimal price;
    private String billingCycle;
    private Boolean active;
}
