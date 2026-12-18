package com.saas.subscription.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class AccessResponse {

    private UUID subscriptionId;
    private UUID tenantId;
    private boolean hasAccess;
    private String status;
    private LocalDateTime validUntil;
    private String reason;
}
