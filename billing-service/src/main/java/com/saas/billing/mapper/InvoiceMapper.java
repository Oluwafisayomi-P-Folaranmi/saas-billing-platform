package com.saas.billing.mapper;

import com.saas.billing.dto.response.InvoiceResponse;
import com.saas.billing.entity.Invoice;

public class InvoiceMapper {

    private InvoiceMapper(){}

    public static InvoiceResponse toResponse(Invoice invoice){

        return InvoiceResponse.builder()
                .id(invoice.getId())
                .userId(invoice.getUserId())
                .subscriptionId(invoice.getSubscriptionId())
                .amount(invoice.getAmount())
                .currency(invoice.getCurrency())
                .status(invoice.getStatus())
                .build();
    }
}