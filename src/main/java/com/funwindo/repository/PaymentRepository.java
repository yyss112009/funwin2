package com.funwindo.repository;

import com.funwindo.domain.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByGatewayOrderId(String gatewayOrderId);
    Optional<Payment> findFirstByBookingIdOrderByCreatedAtDesc(Long bookingId);
    List<Payment> findAllByOrderByCreatedAtDesc();
}
