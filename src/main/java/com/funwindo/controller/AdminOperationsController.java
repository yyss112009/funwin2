package com.funwindo.controller;

import com.funwindo.domain.entity.*;
import com.funwindo.domain.enums.AuthorizationStatus;
import com.funwindo.domain.enums.BookingStatus;
import com.funwindo.repository.*;
import com.funwindo.service.AuditLogService;
import com.funwindo.service.BookingService;
import com.funwindo.service.NotificationService;
import com.funwindo.service.PaymentService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

@Controller
@RequestMapping("/admin")
public class AdminOperationsController {

    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentWebhookLogRepository webhookLogRepository;
    private final RefundRepository refundRepository;
    private final OrganizerRepository organizerRepository;
    private final ListingRepository listingRepository;
    private final CheckInRepository checkInRepository;
    private final PolicyDocumentRepository policyDocumentRepository;
    private final AuditLogRepository auditLogRepository;
    private final BookingService bookingService;
    private final PaymentService paymentService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public AdminOperationsController(BookingRepository bookingRepository,
                                     TicketRepository ticketRepository,
                                     PaymentRepository paymentRepository,
                                     PaymentWebhookLogRepository webhookLogRepository,
                                     RefundRepository refundRepository,
                                     OrganizerRepository organizerRepository,
                                     ListingRepository listingRepository,
                                     CheckInRepository checkInRepository,
                                     PolicyDocumentRepository policyDocumentRepository,
                                     AuditLogRepository auditLogRepository,
                                     BookingService bookingService,
                                     PaymentService paymentService,
                                     NotificationService notificationService,
                                     AuditLogService auditLogService) {
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
        this.paymentRepository = paymentRepository;
        this.webhookLogRepository = webhookLogRepository;
        this.refundRepository = refundRepository;
        this.organizerRepository = organizerRepository;
        this.listingRepository = listingRepository;
        this.checkInRepository = checkInRepository;
        this.policyDocumentRepository = policyDocumentRepository;
        this.auditLogRepository = auditLogRepository;
        this.bookingService = bookingService;
        this.paymentService = paymentService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    // --- Booking Management ---
    @GetMapping("/bookings")
    public String bookings(@RequestParam(required = false) String q, Model model) {
        List<Booking> list = (q != null && !q.isBlank())
                ? bookingRepository.searchBookings(q.trim())
                : bookingRepository.findAllByOrderByCreatedAtDesc();
        model.addAttribute("bookings", list);
        model.addAttribute("query", q != null ? q : "");
        model.addAttribute("pageTitle", "Booking Management | FunWindo Admin");
        return "admin/bookings";
    }

    @GetMapping("/bookings/{id}")
    public String bookingDetail(@PathVariable Long id, Model model) {
        Booking booking = bookingRepository.findById(id).orElseThrow();
        Payment payment = paymentRepository.findFirstByBookingIdOrderByCreatedAtDesc(id).orElse(null);
        List<Ticket> tickets = ticketRepository.findByBookingIdOrderByIdAsc(id);
        model.addAttribute("booking", booking);
        model.addAttribute("payment", payment);
        model.addAttribute("tickets", tickets);
        model.addAttribute("pageTitle", "Booking " + booking.getBookingReference() + " | FunWindo Admin");
        return "admin/booking-detail";
    }

    @PostMapping("/bookings/{id}/resend")
    public String resendNotification(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        Booking booking = bookingRepository.findById(id).orElseThrow();
        notificationService.sendBookingConfirmation(booking);
        auditLogService.record(auth.getName(), "NOTIFICATION_RESEND", "Booking", booking.getBookingReference(),
                "Resent Email & WhatsApp booking confirmation");
        ra.addFlashAttribute("successMessage", "Confirmation notifications resent for " + booking.getBookingReference());
        return "redirect:/admin/bookings/" + id;
    }

    @PostMapping("/tickets/{ticketId}/reissue")
    public String revokeAndReissue(@PathVariable Long ticketId,
                                   @RequestParam Long bookingId,
                                   @RequestParam String reason,
                                   Authentication auth,
                                   RedirectAttributes ra) {
        Ticket replacement = bookingService.revokeAndReissueTicket(ticketId, reason, auth.getName());
        ra.addFlashAttribute("successMessage", "Old ticket voided. Reissued new ticket: " + replacement.getTicketCode());
        return "redirect:/admin/bookings/" + bookingId;
    }

    // --- Payment & Refund Operations ---
    @GetMapping("/payments")
    public String payments(Model model) {
        model.addAttribute("payments", paymentRepository.findAllByOrderByCreatedAtDesc());
        model.addAttribute("refunds", refundRepository.findAllByOrderByCreatedAtDesc());
        model.addAttribute("webhookLogs", webhookLogRepository.findAllByOrderByProcessedAtDesc());
        model.addAttribute("pageTitle", "Payments, Webhooks & Refunds | FunWindo Admin");
        return "admin/payments";
    }

    @PostMapping("/payments/refund")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','FINANCE')")
    public String processRefund(@RequestParam Long bookingId,
                                @RequestParam(required = false) BigDecimal amount,
                                @RequestParam String reason,
                                Authentication auth,
                                RedirectAttributes ra) {
        try {
            Refund r = paymentService.processRefund(bookingId, amount, reason, auth.getName());
            ra.addFlashAttribute("successMessage", "Refund processed: " + r.getGatewayRefundId() + " (INR " + r.getAmount() + ")");
        } catch (Exception ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/payments";
    }

    // --- Organizer Management ---
    @GetMapping("/organizers")
    public String organizers(Model model) {
        model.addAttribute("organizers", organizerRepository.findAllByOrderByBrandNameAsc());
        model.addAttribute("authStatuses", AuthorizationStatus.values());
        model.addAttribute("pageTitle", "Organizer & Provider Operations | FunWindo Admin");
        return "admin/organizers";
    }

    @PostMapping("/organizers/save")
    public String saveOrganizer(@RequestParam(required = false) Long id,
                                @RequestParam String legalName,
                                @RequestParam String brandName,
                                @RequestParam String authorizedContactName,
                                @RequestParam String contactEmail,
                                @RequestParam String contactPhone,
                                @RequestParam AuthorizationStatus authorizationStatus,
                                @RequestParam String writtenAuthorizationRef,
                                @RequestParam BigDecimal commissionRatePercent,
                                @RequestParam String kycStatus,
                                @RequestParam(required = false) String settlementBankMasked,
                                @RequestParam(required = false) String gstNumber,
                                Authentication auth,
                                RedirectAttributes ra) {
        Organizer org = id != null ? organizerRepository.findById(id).orElse(new Organizer()) : new Organizer();
        org.setLegalName(legalName.trim());
        org.setBrandName(brandName.trim());
        org.setAuthorizedContactName(authorizedContactName.trim());
        org.setContactEmail(contactEmail.trim());
        org.setContactPhone(contactPhone.trim());
        org.setAuthorizationStatus(authorizationStatus);
        org.setWrittenAuthorizationRef(writtenAuthorizationRef.trim());
        org.setCommissionRatePercent(commissionRatePercent);
        org.setKycStatus(kycStatus);
        org.setSettlementBankMasked(settlementBankMasked);
        org.setGstNumber(gstNumber);
        organizerRepository.save(org);

        auditLogService.record(auth.getName(), "ORGANIZER_SAVE", "Organizer", org.getBrandName(),
                "Saved organizer " + org.getBrandName() + " (Commission: " + commissionRatePercent + "%, Auth: " + authorizationStatus + ")");
        ra.addFlashAttribute("successMessage", "Organizer '" + org.getBrandName() + "' updated.");
        return "redirect:/admin/organizers";
    }

    // --- Commission & Settlement Reconciliation Reports ---
    public record EventCommissionRow(
            Listing event,
            long eligibleBookings,
            BigDecimal gmv,
            BigDecimal commission,
            BigDecimal estimatedGatewayCharge,
            BigDecimal refundedAmount,
            BigDecimal organizerPayable
    ) {}

    private List<EventCommissionRow> buildCommissionRows() {
        List<Listing> events = listingRepository.findAllByOrderByCreatedAtDesc();
        List<Booking> allBookings = bookingRepository.findAllByOrderByCreatedAtDesc();
        List<Refund> allRefunds = refundRepository.findAllByOrderByCreatedAtDesc();

        List<EventCommissionRow> rows = new ArrayList<>();
        for (Listing ev : events) {
            List<Booking> evConfirmed = allBookings.stream()
                    .filter(b -> b.getListing().getId().equals(ev.getId()) && b.getStatus() == BookingStatus.CONFIRMED)
                    .toList();
            BigDecimal gmv = evConfirmed.stream().map(Booking::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal comm = evConfirmed.stream().map(Booking::getCommissionAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal gatewayFee = gmv.multiply(new BigDecimal("0.02")).setScale(2, RoundingMode.HALF_UP);
            BigDecimal refunded = allRefunds.stream()
                    .filter(r -> r.getBooking().getListing().getId().equals(ev.getId()))
                    .map(Refund::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal payable = gmv.subtract(comm).subtract(gatewayFee).max(BigDecimal.ZERO);

            rows.add(new EventCommissionRow(ev, evConfirmed.size(), gmv, comm, gatewayFee, refunded, payable));
        }
        return rows;
    }

    @GetMapping("/reports")
    public String commissionReports(Model model) {
        model.addAttribute("rows", buildCommissionRows());
        model.addAttribute("pageTitle", "Commission & Settlement Reports | FunWindo Admin");
        return "admin/reports";
    }

    @GetMapping(value = "/reports/export.csv", produces = "text/csv")
    public ResponseEntity<String> exportReportsCsv() {
        StringBuilder csv = new StringBuilder();
        csv.append("Event,Organizer,CommissionRate%,EligibleBookings,GMV_INR,Commission_INR,GatewayCharges_INR,Refunds_INR,OrganizerPayable_INR\n");
        for (EventCommissionRow r : buildCommissionRows()) {
            csv.append('"').append(r.event().getTitle().replace("\"", "\"\"")).append("\",")
               .append('"').append(r.event().getOrganizer().getBrandName().replace("\"", "\"\"")).append("\",")
               .append(r.event().getOrganizer().getCommissionRatePercent()).append(',')
               .append(r.eligibleBookings()).append(',')
               .append(r.gmv()).append(',')
               .append(r.commission()).append(',')
               .append(r.estimatedGatewayCharge()).append(',')
               .append(r.refundedAmount()).append(',')
               .append(r.organizerPayable()).append('\n');
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=funwindo-commission-report.csv")
                .body(csv.toString());
    }

    // --- QR Validation & Gate Check-In Scanner (Page 9 & Page 10) ---
    @GetMapping("/checkin")
    public String checkInPage(@RequestParam(required = false) String bookingRef, Model model) {
        if (bookingRef != null && !bookingRef.isBlank()) {
            bookingRepository.findByBookingReference(bookingRef.trim().toUpperCase()).ifPresent(b -> {
                model.addAttribute("lookupBooking", b);
                model.addAttribute("lookupTickets", ticketRepository.findByBookingIdOrderByIdAsc(b.getId()));
            });
            model.addAttribute("bookingRefQuery", bookingRef.trim());
        }
        model.addAttribute("recentCheckIns", checkInRepository.findTop50ByOrderByCheckedInAtDesc());
        model.addAttribute("pageTitle", "Gate QR Check-In Scanner | FunWindo Staff");
        return "admin/checkin";
    }

    @PostMapping("/checkin/scan")
    public String scanTicket(@RequestParam String tokenOrCode,
                             @RequestParam(defaultValue = "Gate Terminal 1") String deviceReference,
                             Authentication auth,
                             RedirectAttributes ra) {
        CheckIn result = bookingService.validateAndCheckIn(tokenOrCode, auth.getName(), deviceReference);
        ra.addFlashAttribute("lastScan", result);
        return "redirect:/admin/checkin";
    }

    // --- Configurable Policies & Audit Logs ---
    @GetMapping("/policies")
    public String policies(Model model) {
        model.addAttribute("policies", policyDocumentRepository.findAll());
        model.addAttribute("pageTitle", "Configurable Policies | FunWindo Admin");
        return "admin/policies";
    }

    @PostMapping("/policies/save")
    public String savePolicy(@RequestParam Long id,
                             @RequestParam String title,
                             @RequestParam String contentHtml,
                             Authentication auth,
                             RedirectAttributes ra) {
        PolicyDocument doc = policyDocumentRepository.findById(id).orElseThrow();
        doc.setTitle(title.trim());
        doc.setContentHtml(contentHtml);
        doc.setUpdatedBy(auth.getName());
        doc.setUpdatedAt(Instant.now());
        policyDocumentRepository.save(doc);
        auditLogService.record(auth.getName(), "POLICY_UPDATE", "PolicyDocument", doc.getSlug(),
                "Updated policy document: " + doc.getTitle());
        ra.addFlashAttribute("successMessage", "Policy '" + doc.getTitle() + "' updated.");
        return "redirect:/admin/policies";
    }

    @GetMapping("/audit-logs")
    public String auditLogs(Model model) {
        model.addAttribute("logs", auditLogRepository.findTop100ByOrderByCreatedAtDesc());
        model.addAttribute("pageTitle", "Security Audit Logs | FunWindo Admin");
        return "admin/audit-logs";
    }
}
