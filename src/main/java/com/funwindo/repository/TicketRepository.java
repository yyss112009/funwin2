package com.funwindo.repository;

import com.funwindo.domain.entity.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long> {
    Optional<Ticket> findBySignedToken(String signedToken);
    Optional<Ticket> findByTicketCode(String ticketCode);
    List<Ticket> findByBookingIdOrderByIdAsc(Long bookingId);
    List<Ticket> findByBookingBookingReferenceOrderByIdAsc(String bookingReference);
}
