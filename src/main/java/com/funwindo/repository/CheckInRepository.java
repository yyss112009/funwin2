package com.funwindo.repository;

import com.funwindo.domain.entity.CheckIn;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CheckInRepository extends JpaRepository<CheckIn, Long> {
    List<CheckIn> findTop50ByOrderByCheckedInAtDesc();
}
