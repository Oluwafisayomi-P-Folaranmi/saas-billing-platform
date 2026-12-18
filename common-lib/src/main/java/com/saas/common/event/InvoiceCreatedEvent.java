package com.saas.common.event;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
public class InvoiceCreatedEvent {

    private UUID invoiceId;
    private UUID userId;
    private UUID subscriptionId;
    private BigDecimal amount;
    private String currency;
}