package com.saas.subscription.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class ChangePlanRequest {

    @NotNull
    private UUID newPlanId;
}
