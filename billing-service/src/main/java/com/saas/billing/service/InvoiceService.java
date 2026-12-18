package com.saas.billing.service;

import com.saas.billing.entity.Invoice;
import com.saas.billing.messaging.InvoiceEventPublisher;
import com.saas.billing.repository.InvoiceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceEventPublisher publisher;

    // Invoice save + outbox insert commit together — the event can't be lost.
    @Transactional
    public Invoice createInvoice(UUID userId,
                                 UUID subscriptionId,
                                 java.math.BigDecimal amount,
                                 String currency,
                                 LocalDateTime dueDate){

        Invoice invoice = Invoice.builder()
                .userId(userId)
                .subscriptionId(subscriptionId)
                .amount(amount)
                .currency(currency)
                .status("PENDING")
                .dueDate(dueDate)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        Invoice savedInvoice = invoiceRepository.save(invoice);

        publisher.publishInvoiceCreated(savedInvoice);

        return savedInvoice;
    }

    public List<Invoice> getInvoicesByUser(UUID userId){
        return invoiceRepository.findByUserId(userId);
    }
}