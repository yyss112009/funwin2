package com.funwindo.repository;

import com.funwindo.domain.entity.PolicyDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PolicyDocumentRepository extends JpaRepository<PolicyDocument, Long> {
    Optional<PolicyDocument> findBySlug(String slug);
}
