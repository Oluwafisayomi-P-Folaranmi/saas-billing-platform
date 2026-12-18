package com.saas.billing.controller;

import com.saas.billing.dto.request.CreateInvoiceRequest;
import com.saas.billing.dto.response.InvoiceResponse;
import com.saas.billing.entity.Invoice;
import com.saas.billing.mapper.InvoiceMapper;
import com.saas.billing.service.InvoiceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/invoices")
@RequiredArgsConstructor
public class InvoiceController {

    private final InvoiceService invoiceService;

    @PostMapping
    public InvoiceResponse createInvoice(@Valid @RequestBody CreateInvoiceRequest request){

        Invoice invoice = invoiceService.createInvoice(
                request.getUserId(),
                request.getSubscriptionId(),
                request.getAmount(),
                request.getCurrency(),
                request.getDueDate()
        );

        return InvoiceMapper.toResponse(invoice);
    }

    @GetMapping("/user/{userId}")
    public List<InvoiceResponse> getInvoicesByUser(@PathVariable UUID userId){

        return invoiceService.getInvoicesByUser(userId)
                .stream()
                .map(InvoiceMapper::toResponse)
                .collect(Collectors.toList());
    }
}