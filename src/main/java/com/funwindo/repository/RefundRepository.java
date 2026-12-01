package com.funwindo.repository;

import com.funwindo.domain.entity.Refund;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RefundRepository extends JpaRepository<Refund, Long> {
    List<Refund> findAllByOrderByCreatedAtDesc();
}
