package com.saas.billing.mapper;

import com.saas.billing.dto.response.PlanResponse;
import com.saas.billing.entity.Plan;

public class PlanMapper {

    private PlanMapper(){}

    public static PlanResponse toResponse(Plan plan){

        return PlanResponse.builder()
                .id(plan.getId())
                .name(plan.getName())
                .price(plan.getPrice())
                .billingCycle(plan.getBillingCycle())
                .active(plan.getActive())
                .build();
    }
}