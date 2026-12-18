package com.saas.payment.repository;

import com.saas.payment.entity.PaymentTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PaymentRepository extends JpaRepository<PaymentTransaction, Long> {

    PaymentTransaction findByInvoiceId(UUID invoiceId);

    List<PaymentTransaction> findByUserId(UUID userId);
}