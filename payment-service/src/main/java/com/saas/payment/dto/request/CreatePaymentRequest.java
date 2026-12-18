package com.saas.payment.dto.request;

import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class CreatePaymentRequest {
    private UUID userId;
    private UUID invoiceId;
    private BigDecimal amount;
    private String currency;
    private String paymentMethod;
}