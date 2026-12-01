package com.funwindo;

import com.funwindo.config.FunWindoProperties;
import com.funwindo.domain.entity.*;
import com.funwindo.domain.enums.BookingStatus;
import com.funwindo.domain.enums.CheckInResult;
import com.funwindo.domain.enums.TicketStatus;
import com.funwindo.repository.*;
import com.funwindo.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:funwindo_test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class FunWindoAcceptanceTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private ListingRepository listingRepository;
    @Autowired private TicketTypeRepository ticketTypeRepository;
    @Autowired private TicketRepository ticketRepository;
    @Autowired private BookingService bookingService;
    @Autowired private PaymentService paymentService;
    @Autowired private TicketPdfService ticketPdfService;
    @Autowired private QrCodeService qrCodeService;
    @Autowired private CryptoService cryptoService;
    @Autowired private FunWindoProperties properties;

    @Test
    void publicCustomerPagesRenderSuccessfully() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Celebrate New Year 2027 in Style!")));

        mockMvc.perform(get("/new-year-pune"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Find Your New Year Party in Pune!")));

        mockMvc.perform(get("/events/midnight-lumiere-rooftop-baner"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Midnight Lumiere Rooftop Gala 2027")));

        mockMvc.perform(get("/checkout").param("eventSlug", "midnight-lumiere-rooftop-baner"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Transparent Price Breakdown")));

        mockMvc.perform(get("/about-contact")).andExpect(status().isOk());
        mockMvc.perform(get("/policies/terms")).andExpect(status().isOk());
        mockMvc.perform(get("/policies/privacy")).andExpect(status().isOk());
        mockMvc.perform(get("/policies/refund")).andExpect(status().isOk());
        mockMvc.perform(get("/stays")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/login")).andExpect(status().isOk());
    }

    @Test
    void fullLaunchGateEndToEndJourney() throws Exception {
        Listing event = listingRepository.findBySlug("midnight-lumiere-rooftop-baner").orElseThrow();
        TicketType ticketType = event.getTicketTypes().get(0);
        int initialRemaining = ticketType.getRemainingInventory();

        // 1. Create Pending Booking & Reserve Inventory
        BookingService.CheckoutCommand cmd = new BookingService.CheckoutCommand(
                event.getId(),
                List.of(new BookingService.TicketLineRequest(ticketType.getId(), 2)),
                "Aarav Sharma",
                "9876543210",
                "aarav@example.com",
                true,
                true,
                "instagram",
                "paid_social",
                "nye_pune_2027"
        );
        Booking pending = bookingService.createPendingBooking(cmd);
        assertThat(pending.getStatus()).isEqualTo(BookingStatus.PENDING_PAYMENT);
        assertThat(pending.getTotalAmount()).isGreaterThan(BigDecimal.ZERO);

        TicketType reservedCheck = ticketTypeRepository.findById(ticketType.getId()).orElseThrow();
        assertThat(reservedCheck.getReservedInventory()).isEqualTo(2);

        // 2. Create Payment Order & Verify via Idempotent Webhook
        Payment payment = paymentService.createGatewayOrder(pending, "RAZORPAY_TEST");
        String webhookBody = "{\"gatewayOrderId\":\"" + payment.getGatewayOrderId()
                + "\",\"gatewayPaymentId\":\"pay_test_001\",\"eventType\":\"payment.captured\"}";
        String whSig = cryptoService.hmacSha256Hex(webhookBody, properties.webhookSecret());

        String whRes1 = paymentService.processWebhookIdempotently(
                "evt_1001", payment.getGatewayOrderId(), "pay_test_001", "payment.captured", whSig, webhookBody);
        assertThat(whRes1).isEqualTo("PROCESSED_CAPTURED");

        // Duplicate webhook must be safely ignored
        String whRes2 = paymentService.processWebhookIdempotently(
                "evt_1001", payment.getGatewayOrderId(), "pay_test_001", "payment.captured", whSig, webhookBody);
        assertThat(whRes2).isEqualTo("DUPLICATE_IGNORED");

        // 3. Verify Inventory Committed & Tickets Issued
        TicketType postConfirm = ticketTypeRepository.findById(ticketType.getId()).orElseThrow();
        assertThat(postConfirm.getRemainingInventory()).isEqualTo(initialRemaining - 2);
        assertThat(postConfirm.getReservedInventory()).isZero();

        List<Ticket> issued = ticketRepository.findByBookingIdOrderByIdAsc(pending.getId());
        assertThat(issued).hasSize(2);

        // 4. Verify Confirmation Page, QR SVG & PDF Generation
        mockMvc.perform(get("/booking-confirmation/" + pending.getBookingReference()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("BOOKING CONFIRMED")));

        mockMvc.perform(get("/api/tickets/" + issued.get(0).getTicketCode() + "/qr.svg"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("image/svg+xml"));

        mockMvc.perform(get("/api/tickets/" + pending.getBookingReference() + "/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));

        // 5. QR Gate Check-In & Duplicate-Scan Protection
        CheckIn firstScan = bookingService.validateAndCheckIn(issued.get(0).getSignedToken(), "gatestaff", "Gate 1");
        assertThat(firstScan.getResult()).isEqualTo(CheckInResult.CHECKED_IN);

        CheckIn secondScan = bookingService.validateAndCheckIn(issued.get(0).getSignedToken(), "gatestaff", "Gate 1");
        assertThat(secondScan.getResult()).isEqualTo(CheckInResult.ALREADY_USED);

        // 6. Refund Processing
        Refund refund = paymentService.processRefund(pending.getId(), null, "Launch gate refund test", "finance");
        assertThat(refund.getAmount()).isEqualByComparingTo(pending.getTotalAmount());
        Ticket refundedTicket = ticketRepository.findById(issued.get(0).getId()).orElseThrow();
        assertThat(refundedTicket.getStatus()).isEqualTo(TicketStatus.REFUNDED);
    }

    @Test
    void paymentFailureReleasesReservedInventoryAndOversellIsBlocked() {
        Listing event = listingRepository.findBySlug("pulse-neon-dj-night-viman-nagar").orElseThrow();
        TicketType tt = event.getTicketTypes().get(0);
        int startRemaining = tt.getRemainingInventory();

        // Attempt to book more than max/inventory must fail
        BookingService.CheckoutCommand oversell = new BookingService.CheckoutCommand(
                event.getId(),
                List.of(new BookingService.TicketLineRequest(tt.getId(), 999)),
                "Test User", "9876543210", "test@example.com", false, true, null, null, null
        );
        assertThatThrownBy(() -> bookingService.createPendingBooking(oversell))
                .isInstanceOf(IllegalArgumentException.class);

        // Valid booking that fails payment must release reservation
        Booking pending = bookingService.createPendingBooking(new BookingService.CheckoutCommand(
                event.getId(),
                List.of(new BookingService.TicketLineRequest(tt.getId(), 1)),
                "Neha Patil", "9876501234", "neha@example.com", false, true, null, null, null
        ));
        Payment order = paymentService.createGatewayOrder(pending, "CASHFREE_TEST");
        Booking failed = paymentService.markPaymentFailed(order.getGatewayOrderId(), "Customer cancelled");

        assertThat(failed.getStatus()).isEqualTo(BookingStatus.PAYMENT_FAILED);
        assertThat(ticketRepository.findByBookingIdOrderByIdAsc(pending.getId())).isEmpty();
        TicketType afterFail = ticketTypeRepository.findById(tt.getId()).orElseThrow();
        assertThat(afterFail.getRemainingInventory()).isEqualTo(startRemaining);
        assertThat(afterFail.getReservedInventory()).isZero();
    }

    @Test
    void adminModulesRenderCleanlyWhenAuthenticated() throws Exception {
        MvcResult loginPage = mockMvc.perform(get("/admin/login")).andExpect(status().isOk()).andReturn();
        MockHttpSession session = (MockHttpSession) loginPage.getRequest().getSession(false);
        CsrfToken csrfToken = (CsrfToken) loginPage.getRequest().getAttribute(CsrfToken.class.getName());

        MvcResult loginResult = mockMvc.perform(post("/admin/login")
                        .session(session)
                        .param(csrfToken.getParameterName(), csrfToken.getToken())
                        .param("username", "superadmin")
                        .param("password", "FunWindo@2027"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"))
                .andReturn();

        session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();

        for (String path : List.of(
                "/admin", "/admin/events", "/admin/categories", "/admin/bookings",
                "/admin/payments", "/admin/organizers", "/admin/reports",
                "/admin/checkin", "/admin/policies", "/admin/audit-logs"
        )) {
            mockMvc.perform(get(path).session(session)).andExpect(status().isOk());
        }
        mockMvc.perform(get("/admin/reports/export.csv").session(session))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"));
    }
}
