package com.saas.billing.service;

import com.saas.billing.entity.Plan;
import com.saas.billing.repository.PlanRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PlanService {

    private final PlanRepository planRepository;

    public Plan createPlan(String name, java.math.BigDecimal price, String billingCycle){

        Plan plan = Plan.builder()
                .name(name)
                .price(price)
                .billingCycle(billingCycle)
                .active(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        return planRepository.save(plan);
    }

    public java.util.List<Plan> getPlans(){
        return planRepository.findAll();
    }

    public Plan getPlan(java.util.UUID id){
        return planRepository.findById(id)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Plan not found: " + id));
    }
}