package com.funwindo.service;

import com.funwindo.config.FunWindoProperties;
import com.funwindo.domain.entity.*;
import com.funwindo.domain.enums.*;
import com.funwindo.repository.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class BookingService {

    private final ListingRepository listingRepository;
    private final TicketTypeRepository ticketTypeRepository;
    private final CustomerRepository customerRepository;
    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final CheckInRepository checkInRepository;
    private final CryptoService cryptoService;
    private final AuditLogService auditLogService;
    private final AnalyticsService analyticsService;
    private final FunWindoProperties properties;

    public BookingService(ListingRepository listingRepository,
                          TicketTypeRepository ticketTypeRepository,
                          CustomerRepository customerRepository,
                          BookingRepository bookingRepository,
                          TicketRepository ticketRepository,
                          CheckInRepository checkInRepository,
                          CryptoService cryptoService,
                          AuditLogService auditLogService,
                          AnalyticsService analyticsService,
                          FunWindoProperties properties) {
        this.listingRepository = listingRepository;
        this.ticketTypeRepository = ticketTypeRepository;
        this.customerRepository = customerRepository;
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
        this.checkInRepository = checkInRepository;
        this.cryptoService = cryptoService;
        this.auditLogService = auditLogService;
        this.analyticsService = analyticsService;
        this.properties = properties;
    }

    public record TicketLineRequest(Long ticketTypeId, int quantity) {}

    public record CheckoutCommand(
            Long listingId,
            List<TicketLineRequest> lines,
            String customerName,
            String mobileNumber,
            String email,
            boolean whatsappOptIn,
            boolean termsAccepted,
            String utmSource,
            String utmMedium,
            String utmCampaign
    ) {}

    public record PricingBreakdown(
            BigDecimal subtotal,
            BigDecimal platformFee,
            BigDecimal taxAmount,
            BigDecimal discount,
            BigDecimal totalPayable
    ) {}

    public PricingBreakdown calculatePricingServerSide(Listing listing, List<TicketLineRequest> lines) {
        BigDecimal subtotal = BigDecimal.ZERO;
        for (TicketLineRequest req : lines) {
            if (req.quantity() <= 0) continue;
            TicketType tt = ticketTypeRepository.findById(req.ticketTypeId())
                    .orElseThrow(() -> new IllegalArgumentException("Invalid ticket type selected."));
            if (!tt.getListing().getId().equals(listing.getId())) {
                throw new IllegalArgumentException("Ticket type does not belong to selected event.");
            }
            subtotal = subtotal.add(tt.getPrice().multiply(BigDecimal.valueOf(req.quantity())));
        }
        BigDecimal feeRate = listing.getPlatformFeePercent() != null
                ? listing.getPlatformFeePercent() : properties.platformFeePercent();
        BigDecimal gstRate = listing.getTaxPercent() != null
                ? listing.getTaxPercent() : properties.gstPercent();

        BigDecimal platformFee = subtotal.multiply(feeRate)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        // GST calculated on platform convenience fee for transparent Indian marketplace billing
        BigDecimal taxAmount = platformFee.multiply(gstRate)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal discount = BigDecimal.ZERO;
        BigDecimal total = subtotal.add(platformFee).add(taxAmount).subtract(discount);
        return new PricingBreakdown(subtotal, platformFee, taxAmount, discount, total);
    }

    @Transactional
    public Booking createPendingBooking(CheckoutCommand cmd) {
        if (!cmd.termsAccepted()) {
            throw new IllegalArgumentException("You must accept Terms & Conditions, Privacy Policy, and Cancellation Policy.");
        }
        Listing listing = listingRepository.findById(cmd.listingId())
                .orElseThrow(() -> new IllegalArgumentException("Event not found."));
        if (listing.getStatus() != ListingStatus.BOOKING_OPEN) {
            throw new IllegalStateException("Bookings are currently not open for this event (" + listing.getStatus().getDisplayLabel() + ").");
        }
        if (listing.getOrganizer().getAuthorizationStatus() != AuthorizationStatus.AUTHORIZED) {
            throw new IllegalStateException("Event organizer authorization is not active.");
        }

        List<TicketLineRequest> activeLines = cmd.lines().stream()
                .filter(l -> l.quantity() > 0)
                .toList();
        if (activeLines.isEmpty()) {
            throw new IllegalArgumentException("Please select at least one ticket.");
        }

        // Lock each ticket type row in deterministic ID order to prevent deadlocks & overselling
        List<TicketLineRequest> sortedLines = activeLines.stream()
                .sorted(Comparator.comparing(TicketLineRequest::ticketTypeId))
                .toList();

        List<BookingItem> items = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;

        for (TicketLineRequest line : sortedLines) {
            TicketType tt = ticketTypeRepository.findByIdForUpdate(line.ticketTypeId())
                    .orElseThrow(() -> new IllegalArgumentException("Ticket type not found."));
            if (!tt.getListing().getId().equals(listing.getId()) || !tt.isActive()) {
                throw new IllegalArgumentException("Ticket type is unavailable.");
            }
            if (line.quantity() < tt.getMinPerOrder() || line.quantity() > tt.getMaxPerOrder()) {
                throw new IllegalArgumentException("Quantity for " + tt.getName() + " must be between "
                        + tt.getMinPerOrder() + " and " + tt.getMaxPerOrder() + ".");
            }
            if (tt.getAvailableToBook() < line.quantity()) {
                throw new IllegalStateException("Insufficient inventory for " + tt.getName()
                        + ". Available: " + tt.getAvailableToBook());
            }
            // Reserve inventory
            tt.setReservedInventory(tt.getReservedInventory() + line.quantity());
            ticketTypeRepository.save(tt);

            BigDecimal lineTotal = tt.getPrice().multiply(BigDecimal.valueOf(line.quantity()));
            subtotal = subtotal.add(lineTotal);

            BookingItem bi = new BookingItem();
            bi.setTicketType(tt);
            bi.setTicketTypeNameSnapshot(tt.getName());
            bi.setQuantity(line.quantity());
            bi.setUnitPrice(tt.getPrice());
            bi.setLineTotal(lineTotal);
            items.add(bi);
        }

        PricingBreakdown pricing = calculatePricingServerSide(listing, sortedLines);

        Customer customer = customerRepository
                .findFirstByEmailAndMobileNumber(cmd.email().trim().toLowerCase(), cmd.mobileNumber().trim())
                .orElseGet(Customer::new);
        customer.setFullName(cmd.customerName().trim());
        customer.setMobileNumber(cmd.mobileNumber().trim());
        customer.setEmail(cmd.email().trim().toLowerCase());
        customer.setWhatsappOptIn(cmd.whatsappOptIn());
        customer = customerRepository.save(customer);

        Booking booking = new Booking();
        booking.setBookingReference("FW-" + cryptoService.generateRandomToken(6).toUpperCase().replace("-", "X").replace("_", "Y"));
        booking.setCustomer(customer);
        booking.setListing(listing);
        booking.setOrganizer(listing.getOrganizer());
        booking.setBookingType(listing.getBookingType());
        booking.setEventDateSnapshot(listing.getEventDate());
        booking.setSubtotalAmount(pricing.subtotal());
        booking.setPlatformFeeAmount(pricing.platformFee());
        booking.setTaxAmount(pricing.taxAmount());
        booking.setDiscountAmount(pricing.discount());
        booking.setTotalAmount(pricing.totalPayable());

        BigDecimal commRate = listing.getOrganizer().getCommissionRatePercent();
        BigDecimal commAmount = pricing.subtotal().multiply(commRate)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        booking.setCommissionRateSnapshot(commRate);
        booking.setCommissionAmount(commAmount);

        booking.setStatus(BookingStatus.PENDING_PAYMENT);
        booking.setUtmSource(cmd.utmSource());
        booking.setUtmMedium(cmd.utmMedium());
        booking.setUtmCampaign(cmd.utmCampaign());
        booking.setTermsAccepted(true);
        booking.setReservationExpiresAt(Instant.now().plus(properties.reservationMinutes(), ChronoUnit.MINUTES));

        for (BookingItem bi : items) {
            bi.setBooking(booking);
        }
        booking.setItems(items);

        Booking saved = bookingRepository.save(booking);
        analyticsService.track("customer_details_submit", listing.getId(),
                items.get(0).getTicketTypeNameSnapshot(), cmd.utmSource(), saved.getBookingReference());
        return saved;
    }

    @Transactional
    public void commitInventoryAndIssueTickets(Booking booking) {
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            return; // Idempotent guard
        }
        for (BookingItem item : booking.getItems()) {
            TicketType tt = ticketTypeRepository.findByIdForUpdate(item.getTicketType().getId())
                    .orElseThrow();
            int qty = item.getQuantity();
            tt.setReservedInventory(Math.max(0, tt.getReservedInventory() - qty));
            tt.setRemainingInventory(Math.max(0, tt.getRemainingInventory() - qty));
            ticketTypeRepository.save(tt);

            for (int i = 0; i < qty; i++) {
                Ticket ticket = createSignedTicket(booking, item);
                ticketRepository.save(ticket);
            }
        }
        // Auto-mark Sold Out if all ticket types reach zero
        Listing listing = booking.getListing();
        boolean anyRemaining = listing.getTicketTypes().stream()
                .filter(TicketType::isActive)
                .anyMatch(t -> t.getAvailableToBook() > 0);
        if (!anyRemaining && listing.getStatus() == ListingStatus.BOOKING_OPEN) {
            listing.setStatus(ListingStatus.SOLD_OUT);
            listingRepository.save(listing);
        }

        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setUpdatedAt(Instant.now());
        bookingRepository.save(booking);
    }

    @Transactional
    public void releaseReservedInventory(Booking booking, BookingStatus targetStatus) {
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
            return;
        }
        for (BookingItem item : booking.getItems()) {
            TicketType tt = ticketTypeRepository.findByIdForUpdate(item.getTicketType().getId())
                    .orElseThrow();
            tt.setReservedInventory(Math.max(0, tt.getReservedInventory() - item.getQuantity()));
            ticketTypeRepository.save(tt);
        }
        booking.setStatus(targetStatus);
        booking.setUpdatedAt(Instant.now());
        bookingRepository.save(booking);
    }

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void releaseExpiredReservations() {
        List<Booking> expired = bookingRepository.findByStatusAndReservationExpiresAtBefore(
                BookingStatus.PENDING_PAYMENT, Instant.now());
        for (Booking booking : expired) {
            releaseReservedInventory(booking, BookingStatus.EXPIRED);
        }
    }

    private Ticket createSignedTicket(Booking booking, BookingItem item) {
        String rawNonce = cryptoService.generateRandomToken(16);
        String signature = cryptoService.hmacSha256Hex(rawNonce, properties.qrSigningSecret()).substring(0, 24);
        String signedToken = "FW1." + rawNonce + "." + signature;

        Ticket ticket = new Ticket();
        ticket.setTicketCode("TKT-" + cryptoService.generateRandomToken(4).toUpperCase().replace("-", "A").replace("_", "B"));
        ticket.setBooking(booking);
        ticket.setBookingItem(item);
        ticket.setTicketTypeName(item.getTicketTypeNameSnapshot());
        ticket.setSignedToken(signedToken);
        // QR payload contains ONLY opaque signed token — zero customer PII
        ticket.setQrPayload(signedToken);
        ticket.setStatus(TicketStatus.ISSUED);
        return ticket;
    }

    @Transactional
    public CheckIn validateAndCheckIn(String tokenOrCode, String staffUsername, String deviceReference) {
        String input = tokenOrCode == null ? "" : tokenOrCode.trim();
        Optional<Ticket> optTicket = ticketRepository.findBySignedToken(input);
        if (optTicket.isEmpty()) {
            optTicket = ticketRepository.findByTicketCode(input.toUpperCase());
        }

        CheckIn checkIn = new CheckIn();
        checkIn.setStaffUsername(staffUsername);
        checkIn.setDeviceReference(deviceReference);

        if (optTicket.isEmpty()) {
            checkIn.setResult(CheckInResult.INVALID_TOKEN);
            checkIn.setNotes("Unrecognized QR token or ticket code.");
            return checkInRepository.save(checkIn);
        }

        Ticket ticket = optTicket.get();
        checkIn.setTicket(ticket);

        // Verify cryptographic signature if token format FW1.<nonce>.<sig>
        if (ticket.getSignedToken().startsWith("FW1.")) {
            String[] parts = ticket.getSignedToken().split("\\.");
            if (parts.length == 3) {
                String expectedSig = cryptoService.hmacSha256Hex(parts[1], properties.qrSigningSecret()).substring(0, 24);
                if (!cryptoService.constantTimeEquals(parts[2], expectedSig)) {
                    checkIn.setResult(CheckInResult.INVALID_TOKEN);
                    checkIn.setNotes("Ticket signature verification failed.");
                    return checkInRepository.save(checkIn);
                }
            }
        }

        if (ticket.getStatus() == TicketStatus.CHECKED_IN) {
            checkIn.setResult(CheckInResult.ALREADY_USED);
            checkIn.setNotes("Duplicate scan blocked. Already checked in at " + ticket.getCheckedInAt());
            return checkInRepository.save(checkIn);
        }

        if (ticket.getStatus() != TicketStatus.ISSUED) {
            checkIn.setResult(CheckInResult.REVOKED_OR_VOID);
            checkIn.setNotes("Ticket is " + ticket.getStatus().name() + " and cannot be admitted.");
            return checkInRepository.save(checkIn);
        }

        ticket.setStatus(TicketStatus.CHECKED_IN);
        ticket.setCheckedInAt(Instant.now());
        ticketRepository.save(ticket);

        checkIn.setResult(CheckInResult.CHECKED_IN);
        checkIn.setNotes("Admission verified for " + ticket.getTicketTypeName());
        return checkInRepository.save(checkIn);
    }

    @Transactional
    public Ticket revokeAndReissueTicket(Long ticketId, String reason, String adminUsername) {
        Ticket oldTicket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new IllegalArgumentException("Ticket not found."));
        oldTicket.setStatus(TicketStatus.VOID);
        oldTicket.setVoidReason(reason);
        ticketRepository.save(oldTicket);

        Ticket replacement = createSignedTicket(oldTicket.getBooking(), oldTicket.getBookingItem());
        Ticket saved = ticketRepository.save(replacement);

        auditLogService.record(adminUsername, "TICKET_REISSUE", "Ticket", String.valueOf(ticketId),
                "Voided " + oldTicket.getTicketCode() + " and reissued " + saved.getTicketCode() + ". Reason: " + reason);
        return saved;
    }
}
