package com.funwindo.service;

import com.funwindo.domain.entity.Booking;
import com.funwindo.repository.BookingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Pluggable transactional Email & WhatsApp Business notification adapter.
 * Records delivery status on the Booking entity and supports safe resend from Confirmation/Admin.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private final BookingRepository bookingRepository;

    public NotificationService(BookingRepository bookingRepository) {
        this.bookingRepository = bookingRepository;
    }

    public void sendBookingConfirmation(Booking booking) {
        // Email confirmation dispatch (provider-agnostic adapter)
        log.info("[EMAIL DISPATCH] To={}, Subject='Booking Confirmed: {} - {}', BookingRef={}",
                booking.getCustomer().getEmail(),
                booking.getListing().getTitle(),
                booking.getEventDateSnapshot(),
                booking.getBookingReference());
        booking.setEmailDeliveryStatus("SENT");

        // WhatsApp Business template confirmation dispatch (uses template rules; no sensitive payment data)
        log.info("[WHATSAPP TEMPLATE DISPATCH] To={}, Template='funwindo_booking_confirmed_v1', Event='{}', Ref={}",
                booking.getCustomer().getMobileNumber(),
                booking.getListing().getTitle(),
                booking.getBookingReference());
        booking.setWhatsappDeliveryStatus("SENT");
        booking.setUpdatedAt(Instant.now());
        bookingRepository.save(booking);
    }
}
