package com.funwindo.controller;

import com.funwindo.config.FunWindoProperties;
import com.funwindo.domain.entity.Booking;
import com.funwindo.domain.entity.Payment;
import com.funwindo.domain.entity.Ticket;
import com.funwindo.domain.enums.BookingStatus;
import com.funwindo.repository.BookingRepository;
import com.funwindo.repository.PaymentRepository;
import com.funwindo.repository.TicketRepository;
import com.funwindo.service.AnalyticsService;
import com.funwindo.service.CryptoService;
import com.funwindo.service.PaymentService;
import com.funwindo.service.QrCodeService;
import com.funwindo.service.TicketPdfService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class PaymentApiController {

    private final PaymentService paymentService;
    private final CryptoService cryptoService;
    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final TicketRepository ticketRepository;
    private final QrCodeService qrCodeService;
    private final TicketPdfService ticketPdfService;
    private final AnalyticsService analyticsService;
    private final FunWindoProperties properties;

    public PaymentApiController(PaymentService paymentService,
                                CryptoService cryptoService,
                                BookingRepository bookingRepository,
                                PaymentRepository paymentRepository,
                                TicketRepository ticketRepository,
                                QrCodeService qrCodeService,
                                TicketPdfService ticketPdfService,
                                AnalyticsService analyticsService,
                                FunWindoProperties properties) {
        this.paymentService = paymentService;
        this.cryptoService = cryptoService;
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.ticketRepository = ticketRepository;
        this.qrCodeService = qrCodeService;
        this.ticketPdfService = ticketPdfService;
        this.analyticsService = analyticsService;
        this.properties = properties;
    }

    /**
     * Simulates an external gateway SDK response in test mode only so the client demo
     * runs end-to-end without exposing gateway secret keys in browser JS.
     */
    @PostMapping("/payments/demo-gateway-authorize")
    public ResponseEntity<?> demoAuthorize(@RequestBody Map<String, String> payload) {
        if (!properties.gatewayProvider().endsWith("_TEST")) {
            return ResponseEntity.badRequest().body(Map.of("error", "Demo authorization disabled in live mode"));
        }
        String orderId = payload.get("gatewayOrderId");
        String method = payload.getOrDefault("paymentMethod", "UPI");
        String paymentId = "pay_fw_" + cryptoService.generateRandomToken(8);
        String signature = paymentService.computeServerPaymentSignature(orderId, paymentId);
        return ResponseEntity.ok(Map.of(
                "gatewayOrderId", orderId,
                "gatewayPaymentId", paymentId,
                "gatewaySignature", signature,
                "paymentMethod", method
        ));
    }

    @PostMapping("/payments/verify")
    public ResponseEntity<?> verifyPayment(@RequestBody Map<String, String> payload) {
        try {
            String orderId = payload.get("gatewayOrderId");
            String paymentId = payload.get("gatewayPaymentId");
            String signature = payload.get("gatewaySignature");
            String method = payload.getOrDefault("paymentMethod", "UPI");
            Booking confirmed = paymentService.verifyAndCapturePayment(orderId, paymentId, signature, method);
            return ResponseEntity.ok(Map.of(
                    "status", confirmed.getStatus().name(),
                    "bookingReference", confirmed.getBookingReference(),
                    "redirectUrl", "/booking-confirmation/" + confirmed.getBookingReference()
            ));
        } catch (SecurityException ex) {
            return ResponseEntity.status(400).body(Map.of("error", ex.getMessage()));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/payments/fail")
    public ResponseEntity<?> failPayment(@RequestBody Map<String, String> payload) {
        String orderId = payload.get("gatewayOrderId");
        String reason = payload.getOrDefault("reason", "Payment cancelled by customer");
        Booking booking = paymentService.markPaymentFailed(orderId, reason);
        return ResponseEntity.ok(Map.of(
                "status", booking.getStatus().name(),
                "bookingReference", booking.getBookingReference(),
                "retryUrl", "/checkout?eventSlug=" + booking.getListing().getSlug()
        ));
    }

    @PostMapping("/webhooks/payment")
    public ResponseEntity<?> handleWebhook(
            @RequestHeader(value = "X-FunWindo-Signature", required = false) String signature,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody String rawBody) {
        try {
            // Simple JSON parsing via Jackson ObjectMapper
            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            var node = mapper.readTree(rawBody);
            String orderId = node.path("gatewayOrderId").asText();
            String paymentId = node.path("gatewayPaymentId").asText("pay_wh_" + orderId);
            String eventType = node.path("eventType").asText("payment.captured");
            String key = (idempotencyKey != null && !idempotencyKey.isBlank())
                    ? idempotencyKey : (eventType + ":" + orderId);

            String result = paymentService.processWebhookIdempotently(key, orderId, paymentId, eventType, signature, rawBody);
            return ResponseEntity.ok(Map.of("result", result));
        } catch (SecurityException ex) {
            return ResponseEntity.status(401).body(Map.of("error", ex.getMessage()));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @GetMapping(value = "/tickets/{ticketCode}/qr.svg", produces = "image/svg+xml")
    public ResponseEntity<String> ticketQrSvg(@PathVariable String ticketCode) {
        Ticket ticket = ticketRepository.findByTicketCode(ticketCode)
                .orElseThrow(() -> new IllegalArgumentException("Ticket not found"));
        return ResponseEntity.ok(qrCodeService.toSvg(ticket.getQrPayload(), 200));
    }

    @GetMapping(value = "/tickets/{bookingReference}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> downloadTicketPdf(@PathVariable String bookingReference) {
        Booking booking = bookingRepository.findByBookingReference(bookingReference)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found"));
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            return ResponseEntity.badRequest().build();
        }
        Payment payment = paymentRepository.findFirstByBookingIdOrderByCreatedAtDesc(booking.getId()).orElse(null);
        List<Ticket> tickets = ticketRepository.findByBookingIdOrderByIdAsc(booking.getId());
        byte[] pdfBytes = ticketPdfService.generateBookingTicketsPdf(booking, payment, tickets);

        analyticsService.track("ticket_download", booking.getListing().getId(), null,
                booking.getUtmSource(), booking.getBookingReference());

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=FunWindo-Tickets-" + bookingReference + ".pdf")
                .body(pdfBytes);
    }

    @PostMapping("/analytics/track")
    public ResponseEntity<?> trackEvent(@RequestBody Map<String, Object> body) {
        String eventName = (String) body.get("eventName");
        Long listingId = body.get("listingId") instanceof Number n ? n.longValue() : null;
        String ticketType = (String) body.get("ticketType");
        String campaignSource = (String) body.get("campaignSource");
        String orderReference = (String) body.get("orderReference");
        analyticsService.track(eventName, listingId, ticketType, campaignSource, orderReference);
        return ResponseEntity.ok(Map.of("ok", true));
    }
}
