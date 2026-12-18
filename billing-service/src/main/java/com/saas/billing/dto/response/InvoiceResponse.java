package com.saas.billing.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
public class InvoiceResponse {

    private UUID id;

    private UUID userId;

    private UUID subscriptionId;

    private BigDecimal amount;

    private String currency;

    private String status;
}