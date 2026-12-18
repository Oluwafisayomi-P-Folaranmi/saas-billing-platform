package com.saas.billing.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class CreateInvoiceRequest {

    @NotNull
    private UUID userId;

    @NotNull
    private UUID subscriptionId;

    @NotNull
    private BigDecimal amount;

    @NotNull
    private String currency;

    private LocalDateTime dueDate;
}