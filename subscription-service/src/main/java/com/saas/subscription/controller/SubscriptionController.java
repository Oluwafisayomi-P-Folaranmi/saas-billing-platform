package com.saas.subscription.controller;

import com.saas.subscription.dto.request.ChangePlanRequest;
import com.saas.subscription.dto.request.CreateSubscriptionRequest;
import com.saas.subscription.dto.response.AccessResponse;
import com.saas.subscription.dto.response.SubscriptionResponse;
import com.saas.subscription.mapper.SubscriptionMapper;
import com.saas.subscription.service.SubscriptionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    @PostMapping
    public SubscriptionResponse create(@Valid @RequestBody CreateSubscriptionRequest request) {
        return SubscriptionMapper.toResponse(
                subscriptionService.create(
                        request.getTenantId(),
                        request.getUserId(),
                        request.getPlanId()));
    }

    @GetMapping("/{id}")
    public SubscriptionResponse get(@PathVariable UUID id) {
        return SubscriptionMapper.toResponse(subscriptionService.getById(id));
    }

    @GetMapping("/tenant/{tenantId}")
    public List<SubscriptionResponse> getByTenant(@PathVariable UUID tenantId) {
        return subscriptionService.getByTenant(tenantId)
                .stream()
                .map(SubscriptionMapper::toResponse)
                .collect(Collectors.toList());
    }

    @GetMapping("/{id}/access")
    public AccessResponse access(@PathVariable UUID id) {
        return subscriptionService.checkAccess(id);
    }

    /**
     * Mid-cycle plan change. Plan/entitlement switches immediately; the prorated
     * difference for the unused part of the period lands in prorationBalance and
     * settles on the next renewal invoice.
     */
    @PostMapping("/{id}/change-plan")
    public SubscriptionResponse changePlan(@PathVariable UUID id,
                                           @Valid @RequestBody ChangePlanRequest request) {
        return SubscriptionMapper.toResponse(
                subscriptionService.changePlan(id, request.getNewPlanId()));
    }

    /**
     * Default: cancel at period end (access continues until currentPeriodEnd,
     * then no renewal). Pass ?immediate=true to end access right now.
     */
    @PostMapping("/{id}/cancel")
    public SubscriptionResponse cancel(@PathVariable UUID id,
                                       @RequestParam(defaultValue = "false") boolean immediate) {
        return SubscriptionMapper.toResponse(subscriptionService.cancel(id, immediate));
    }

    /** Revoke a scheduled cancellation while the subscription is still ACTIVE. */
    @PostMapping("/{id}/resume")
    public SubscriptionResponse resume(@PathVariable UUID id) {
        return SubscriptionMapper.toResponse(subscriptionService.resume(id));
    }
}
