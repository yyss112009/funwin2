package com.funwindo.repository;

import com.funwindo.domain.entity.Listing;
import com.funwindo.domain.enums.ListingStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ListingRepository extends JpaRepository<Listing, Long> {
    Optional<Listing> findBySlug(String slug);
    List<Listing> findByStatusInOrderByFeaturedDescCreatedAtDesc(Collection<ListingStatus> statuses);
    List<Listing> findByCategorySlugAndStatusInOrderByFeaturedDescCreatedAtDesc(String categorySlug, Collection<ListingStatus> statuses);
    List<Listing> findAllByOrderByCreatedAtDesc();
}
