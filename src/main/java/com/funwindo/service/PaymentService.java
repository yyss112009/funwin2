package com.funwindo.service;

import com.funwindo.config.FunWindoProperties;
import com.funwindo.domain.entity.*;
import com.funwindo.domain.enums.*;
import com.funwindo.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentWebhookLogRepository webhookLogRepository;
    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final RefundRepository refundRepository;
    private final BookingService bookingService;
    private final CryptoService cryptoService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;
    private final AnalyticsService analyticsService;
    private final FunWindoProperties properties;

    public PaymentService(PaymentRepository paymentRepository,
                          PaymentWebhookLogRepository webhookLogRepository,
                          BookingRepository bookingRepository,
                          TicketRepository ticketRepository,
                          RefundRepository refundRepository,
                          BookingService bookingService,
                          CryptoService cryptoService,
                          NotificationService notificationService,
                          AuditLogService auditLogService,
                          AnalyticsService analyticsService,
                          FunWindoProperties properties) {
        this.paymentRepository = paymentRepository;
        this.webhookLogRepository = webhookLogRepository;
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
        this.refundRepository = refundRepository;
        this.bookingService = bookingService;
        this.cryptoService = cryptoService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
        this.analyticsService = analyticsService;
        this.properties = properties;
    }

    @Transactional
    public Payment createGatewayOrder(Booking booking, String preferredGateway) {
        Optional<Payment> existing = paymentRepository.findFirstByBookingIdOrderByCreatedAtDesc(booking.getId());
        if (existing.isPresent() && existing.get().getStatus() == PaymentStatus.CREATED) {
            return existing.get();
        }
        String gateway = (preferredGateway != null && !preferredGateway.isBlank())
                ? preferredGateway : properties.gatewayProvider();
        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setGateway(gateway);
        payment.setGatewayOrderId("order_fw_" + cryptoService.generateRandomToken(8));
        payment.setAmount(booking.getTotalAmount());
        payment.setStatus(PaymentStatus.CREATED);
        Payment saved = paymentRepository.save(payment);

        analyticsService.track("payment_initiated", booking.getListing().getId(),
                booking.getItems().isEmpty() ? null : booking.getItems().get(0).getTicketTypeNameSnapshot(),
                booking.getUtmSource(), booking.getBookingReference());
        return saved;
    }

    /**
     * Generates a server-signed test gateway signature so demo hosted checkout mimics
     * Razorpay/Cashfree HMAC signature flow without ever exposing the secret key to the frontend.
     */
    public String computeServerPaymentSignature(String gatewayOrderId, String gatewayPaymentId) {
        return cryptoService.hmacSha256Hex(gatewayOrderId + "|" + gatewayPaymentId, properties.gatewayKeySecret());
    }

    @Transactional
    public Booking verifyAndCapturePayment(String gatewayOrderId,
                                           String gatewayPaymentId,
                                           String gatewaySignature,
                                           String paymentMethod) {
        Payment payment = paymentRepository.findByGatewayOrderId(gatewayOrderId)
                .orElseThrow(() -> new IllegalArgumentException("Payment order not found."));

        Booking booking = payment.getBooking();
        if (payment.getStatus() == PaymentStatus.CAPTURED && booking.getStatus() == BookingStatus.CONFIRMED) {
            return booking;
        }
        if (booking.getStatus() == BookingStatus.EXPIRED || booking.getStatus() == BookingStatus.CANCELLED) {
            throw new IllegalStateException("Booking reservation has expired. Please start a new checkout.");
        }

        // Strict server-side HMAC-SHA256 verification
        String expectedSignature = computeServerPaymentSignature(gatewayOrderId, gatewayPaymentId);
        if (!cryptoService.constantTimeEquals(expectedSignature, gatewaySignature)) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setRawPayloadSummary("Signature verification failed");
            paymentRepository.save(payment);
            bookingService.releaseReservedInventory(booking, BookingStatus.PAYMENT_FAILED);
            analyticsService.track("payment_failed", booking.getListing().getId(), null,
                    booking.getUtmSource(), booking.getBookingReference());
            throw new SecurityException("Payment signature verification failed.");
        }

        payment.setGatewayPaymentId(gatewayPaymentId);
        payment.setGatewaySignature(gatewaySignature);
        payment.setPaymentMethod(paymentMethod != null ? paymentMethod : "UPI");
        payment.setStatus(PaymentStatus.CAPTURED);
        payment.setVerifiedAt(Instant.now());
        payment.setRawPayloadSummary("Verified server-side via HMAC-SHA256");
        paymentRepository.save(payment);

        bookingService.commitInventoryAndIssueTickets(booking);
        notificationService.sendBookingConfirmation(booking);

        analyticsService.track("payment_success", booking.getListing().getId(), null,
                booking.getUtmSource(), booking.getBookingReference());
        analyticsService.track("booking_confirmed", booking.getListing().getId(), null,
                booking.getUtmSource(), booking.getBookingReference());
        return booking;
    }

    @Transactional
    public Booking markPaymentFailed(String gatewayOrderId, String reason) {
        Payment payment = paymentRepository.findByGatewayOrderId(gatewayOrderId)
                .orElseThrow(() -> new IllegalArgumentException("Payment order not found."));
        if (payment.getStatus() == PaymentStatus.CAPTURED) {
            return payment.getBooking();
        }
        payment.setStatus(PaymentStatus.FAILED);
        payment.setRawPayloadSummary(reason != null ? reason : "Payment cancelled or failed at gateway");
        paymentRepository.save(payment);

        Booking booking = payment.getBooking();
        bookingService.releaseReservedInventory(booking, BookingStatus.PAYMENT_FAILED);
        analyticsService.track("payment_failed", booking.getListing().getId(), null,
                booking.getUtmSource(), booking.getBookingReference());
        return booking;
    }

    /**
     * Idempotent webhook handler: repeated gateway notifications do not create duplicate bookings/tickets.
     */
    @Transactional
    public String processWebhookIdempotently(String idempotencyKey,
                                             String gatewayOrderId,
                                             String gatewayPaymentId,
                                             String eventType,
                                             String webhookSignature,
                                             String rawBody) {
        Optional<PaymentWebhookLog> existing = webhookLogRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return "DUPLICATE_IGNORED";
        }

        String expectedWebhookSig = cryptoService.hmacSha256Hex(rawBody, properties.webhookSecret());
        boolean validSig = cryptoService.constantTimeEquals(expectedWebhookSig, webhookSignature);

        PaymentWebhookLog log = new PaymentWebhookLog();
        log.setIdempotencyKey(idempotencyKey);
        log.setGatewayOrderId(gatewayOrderId);
        log.setEventType(eventType);
        log.setPayloadHash(cryptoService.sha256Hex(rawBody));

        if (!validSig) {
            log.setStatus("REJECTED_INVALID_SIGNATURE");
            webhookLogRepository.save(log);
            throw new SecurityException("Invalid webhook signature");
        }

        if ("payment.captured".equalsIgnoreCase(eventType)) {
            String serverSig = computeServerPaymentSignature(gatewayOrderId, gatewayPaymentId);
            verifyAndCapturePayment(gatewayOrderId, gatewayPaymentId, serverSig, "GATEWAY_WEBHOOK");
            log.setStatus("PROCESSED_CAPTURED");
        } else if ("payment.failed".equalsIgnoreCase(eventType)) {
            markPaymentFailed(gatewayOrderId, "Gateway webhook payment.failed");
            log.setStatus("PROCESSED_FAILED");
        } else {
            log.setStatus("IGNORED_EVENT_TYPE");
        }
        webhookLogRepository.save(log);
        return log.getStatus();
    }

    @Transactional
    public Refund processRefund(Long bookingId, BigDecimal amount, String reason, String adminUsername) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found."));
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new IllegalStateException("Only confirmed bookings can be refunded.");
        }
        Payment payment = paymentRepository.findFirstByBookingIdOrderByCreatedAtDesc(bookingId)
                .orElseThrow(() -> new IllegalStateException("No payment record found for booking."));

        BigDecimal refundAmount = (amount != null && amount.compareTo(BigDecimal.ZERO) > 0)
                ? amount : booking.getTotalAmount();
        if (refundAmount.compareTo(booking.getTotalAmount()) > 0) {
            throw new IllegalArgumentException("Refund amount cannot exceed paid total.");
        }

        Refund refund = new Refund();
        refund.setBooking(booking);
        refund.setPayment(payment);
        refund.setGatewayRefundId("rfnd_fw_" + cryptoService.generateRandomToken(6));
        refund.setAmount(refundAmount);
        refund.setReason(reason);
        refund.setStatus(RefundStatus.PROCESSED);
        refund.setProcessedBy(adminUsername);
        refundRepository.save(refund);

        payment.setStatus(PaymentStatus.REFUNDED);
        paymentRepository.save(payment);

        booking.setStatus(BookingStatus.REFUNDED);
        booking.setUpdatedAt(Instant.now());
        bookingRepository.save(booking);

        List<Ticket> tickets = ticketRepository.findByBookingIdOrderByIdAsc(bookingId);
        for (Ticket t : tickets) {
            if (t.getStatus() == TicketStatus.ISSUED || t.getStatus() == TicketStatus.CHECKED_IN) {
                t.setStatus(TicketStatus.REFUNDED);
                t.setVoidReason("Booking refunded: " + reason);
                ticketRepository.save(t);
            }
        }

        auditLogService.record(adminUsername, "REFUND_PROCESSED", "Booking", booking.getBookingReference(),
                "Refunded INR " + refundAmount + " (" + refund.getGatewayRefundId() + "). Reason: " + reason);
        return refund;
    }
}
