package com.saas.billing.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
public class PlanResponse {

    private UUID id;
    private String name;
    private BigDecimal price;
    private String billingCycle;
    private Boolean active;
}