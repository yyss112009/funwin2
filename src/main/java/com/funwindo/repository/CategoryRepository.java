package com.funwindo.repository;

import com.funwindo.domain.entity.Category;
import com.funwindo.domain.enums.CategoryStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    Optional<Category> findBySlug(String slug);
    List<Category> findAllByOrderByDisplayOrderAsc();
    List<Category> findByStatusOrderByDisplayOrderAsc(CategoryStatus status);
}
