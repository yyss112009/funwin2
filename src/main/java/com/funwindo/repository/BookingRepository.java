package com.funwindo.repository;

import com.funwindo.domain.entity.Booking;
import com.funwindo.domain.enums.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {
    Optional<Booking> findByBookingReference(String bookingReference);
    List<Booking> findAllByOrderByCreatedAtDesc();
    List<Booking> findByStatusAndReservationExpiresAtBefore(BookingStatus status, Instant cutoff);

    @Query("SELECT b FROM Booking b WHERE LOWER(b.bookingReference) LIKE LOWER(CONCAT('%', :q, '%')) " +
           "OR LOWER(b.customer.email) LIKE LOWER(CONCAT('%', :q, '%')) " +
           "OR b.customer.mobileNumber LIKE CONCAT('%', :q, '%') " +
           "OR LOWER(b.listing.title) LIKE LOWER(CONCAT('%', :q, '%')) " +
           "ORDER BY b.createdAt DESC")
    List<Booking> searchBookings(@Param("q") String query);
}
