package com.saas.payment.controller;

import com.saas.payment.dto.request.CreatePaymentRequest;
import com.saas.payment.dto.response.PaymentResponse;
import com.saas.payment.entity.PaymentTransaction;
import com.saas.payment.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @RequestBody CreatePaymentRequest request) {

        return ResponseEntity.ok(paymentService.createPayment(request));
    }

    @GetMapping("/invoice/{invoiceId}")
    public ResponseEntity<PaymentTransaction> getByInvoice(
            @PathVariable UUID invoiceId) {

        return ResponseEntity.ok(paymentService.getByInvoiceId(invoiceId));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<PaymentTransaction>> getByUser(
            @PathVariable UUID userId) {

        return ResponseEntity.ok(paymentService.getByUserId(userId));
    }
}