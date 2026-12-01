package com.funwindo.repository;

import com.funwindo.domain.entity.PaymentWebhookLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentWebhookLogRepository extends JpaRepository<PaymentWebhookLog, Long> {
    Optional<PaymentWebhookLog> findByIdempotencyKey(String idempotencyKey);
    List<PaymentWebhookLog> findAllByOrderByProcessedAtDesc();
}
