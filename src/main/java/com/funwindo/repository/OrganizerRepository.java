package com.funwindo.repository;

import com.funwindo.domain.entity.Organizer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrganizerRepository extends JpaRepository<Organizer, Long> {
    List<Organizer> findAllByOrderByBrandNameAsc();
}
