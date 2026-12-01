package com.funwindo.repository;

import com.funwindo.domain.entity.Subcategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SubcategoryRepository extends JpaRepository<Subcategory, Long> {
    Optional<Subcategory> findBySlug(String slug);
    List<Subcategory> findByCategorySlugAndActiveTrueOrderByDisplayOrderAsc(String categorySlug);
    List<Subcategory> findAllByOrderByDisplayOrderAsc();
}
