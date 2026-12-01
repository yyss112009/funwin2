package com.funwindo.controller;

import com.funwindo.config.FunWindoProperties;
import com.funwindo.domain.entity.Booking;
import com.funwindo.domain.entity.Listing;
import com.funwindo.domain.entity.Payment;
import com.funwindo.domain.entity.Ticket;
import com.funwindo.domain.entity.TicketType;
import com.funwindo.domain.enums.BookingStatus;
import com.funwindo.domain.enums.ListingStatus;
import com.funwindo.repository.BookingRepository;
import com.funwindo.repository.ListingRepository;
import com.funwindo.repository.PaymentRepository;
import com.funwindo.repository.TicketRepository;
import com.funwindo.service.AnalyticsService;
import com.funwindo.service.BookingService;
import com.funwindo.service.NotificationService;
import com.funwindo.service.PaymentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Controller
public class CheckoutController {

    private static final Pattern INDIA_MOBILE_PATTERN = Pattern.compile("^[6-9]\\d{9}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final ListingRepository listingRepository;
    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final TicketRepository ticketRepository;
    private final BookingService bookingService;
    private final PaymentService paymentService;
    private final NotificationService notificationService;
    private final AnalyticsService analyticsService;
    private final FunWindoProperties properties;

    public CheckoutController(ListingRepository listingRepository,
                              BookingRepository bookingRepository,
                              PaymentRepository paymentRepository,
                              TicketRepository ticketRepository,
                              BookingService bookingService,
                              PaymentService paymentService,
                              NotificationService notificationService,
                              AnalyticsService analyticsService,
                              FunWindoProperties properties) {
        this.listingRepository = listingRepository;
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.ticketRepository = ticketRepository;
        this.bookingService = bookingService;
        this.paymentService = paymentService;
        this.notificationService = notificationService;
        this.analyticsService = analyticsService;
        this.properties = properties;
    }

    @GetMapping({"/checkout", "/booking"})
    public String showCheckout(@RequestParam(required = false) String eventSlug,
                               HttpServletRequest request,
                               HttpSession session,
                               Model model) {
        Listing event;
        if (eventSlug != null && !eventSlug.isBlank()) {
            event = listingRepository.findBySlug(eventSlug)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        } else {
            event = listingRepository.findByStatusInOrderByFeaturedDescCreatedAtDesc(List.of(ListingStatus.BOOKING_OPEN))
                    .stream().findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No open events available"));
        }

        List<TicketType> activeTickets = event.getTicketTypes().stream()
                .filter(TicketType::isActive)
                .toList();

        List<BookingService.TicketLineRequest> initialLines = new ArrayList<>();
        for (TicketType tt : activeTickets) {
            String param = request.getParameter("qty_" + tt.getId());
            int qty = 0;
            if (param != null && !param.isBlank()) {
                try {
                    qty = Math.max(0, Integer.parseInt(param));
                } catch (NumberFormatException ignored) {}
            }
            initialLines.add(new BookingService.TicketLineRequest(tt.getId(), qty));
        }
        // Default 1 pass of first available ticket if user clicked global "Book Passes" directly
        if (initialLines.stream().allMatch(l -> l.quantity() == 0) && !activeTickets.isEmpty()) {
            TicketType firstAvailable = activeTickets.stream()
                    .filter(t -> t.getAvailableToBook() > 0)
                    .findFirst().orElse(activeTickets.get(0));
            initialLines = activeTickets.stream()
                    .map(t -> new BookingService.TicketLineRequest(t.getId(), t.getId().equals(firstAvailable.getId()) ? 1 : 0))
                    .toList();
        }

        BookingService.PricingBreakdown pricing = bookingService.calculatePricingServerSide(event, initialLines);

        model.addAttribute("event", event);
        model.addAttribute("tickets", activeTickets);
        model.addAttribute("initialLines", initialLines);
        model.addAttribute("pricing", pricing);
        model.addAttribute("feePercent", event.getPlatformFeePercent() != null ? event.getPlatformFeePercent() : properties.platformFeePercent());
        model.addAttribute("gstPercent", event.getTaxPercent() != null ? event.getTaxPercent() : properties.gstPercent());
        model.addAttribute("gatewayKeyId", properties.gatewayKeyId());
        model.addAttribute("gatewayProvider", properties.gatewayProvider());
        model.addAttribute("pageTitle", "Checkout — " + event.getTitle() + " | FunWindo.com");

        analyticsService.track("checkout_start", event.getId(), null,
                (String) session.getAttribute("utm_source"), null);
        return "checkout";
    }

    @PostMapping({"/checkout/create-order", "/booking/create-order"})
    public String createPendingOrderAndPay(@RequestParam Long listingId,
                                           @RequestParam String customerName,
                                           @RequestParam String mobileNumber,
                                           @RequestParam String email,
                                           @RequestParam(defaultValue = "false") boolean whatsappOptIn,
                                           @RequestParam(defaultValue = "false") boolean termsAccepted,
                                           @RequestParam(defaultValue = "RAZORPAY_TEST") String gateway,
                                           HttpServletRequest request,
                                           HttpSession session,
                                           Model model) {
        Listing event = listingRepository.findById(listingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));

        List<TicketType> activeTickets = event.getTicketTypes().stream().filter(TicketType::isActive).toList();
        List<BookingService.TicketLineRequest> lines = new ArrayList<>();
        for (TicketType tt : activeTickets) {
            String param = request.getParameter("qty_" + tt.getId());
            int qty = 0;
            if (param != null && !param.isBlank()) {
                try {
                    qty = Math.max(0, Integer.parseInt(param));
                } catch (NumberFormatException ignored) {}
            }
            lines.add(new BookingService.TicketLineRequest(tt.getId(), qty));
        }

        String error = validateCustomerInputs(customerName, mobileNumber, email, termsAccepted, lines);
        if (error != null) {
            BookingService.PricingBreakdown pricing = bookingService.calculatePricingServerSide(event, lines);
            model.addAttribute("event", event);
            model.addAttribute("tickets", activeTickets);
            model.addAttribute("initialLines", lines);
            model.addAttribute("pricing", pricing);
            model.addAttribute("feePercent", event.getPlatformFeePercent() != null ? event.getPlatformFeePercent() : properties.platformFeePercent());
            model.addAttribute("gstPercent", event.getTaxPercent() != null ? event.getTaxPercent() : properties.gstPercent());
            model.addAttribute("errorMessage", error);
            model.addAttribute("customerName", customerName);
            model.addAttribute("mobileNumber", mobileNumber);
            model.addAttribute("email", email);
            model.addAttribute("pageTitle", "Checkout — " + event.getTitle() + " | FunWindo.com");
            return "checkout";
        }

        try {
            BookingService.CheckoutCommand cmd = new BookingService.CheckoutCommand(
                    listingId, lines, customerName, mobileNumber, email, whatsappOptIn, termsAccepted,
                    (String) session.getAttribute("utm_source"),
                    (String) session.getAttribute("utm_medium"),
                    (String) session.getAttribute("utm_campaign")
            );
            Booking booking = bookingService.createPendingBooking(cmd);
            Payment payment = paymentService.createGatewayOrder(booking, gateway);
            return "redirect:/checkout/gateway/" + booking.getBookingReference() + "?orderId=" + payment.getGatewayOrderId();
        } catch (IllegalArgumentException | IllegalStateException ex) {
            BookingService.PricingBreakdown pricing = bookingService.calculatePricingServerSide(event, lines);
            model.addAttribute("event", event);
            model.addAttribute("tickets", activeTickets);
            model.addAttribute("initialLines", lines);
            model.addAttribute("pricing", pricing);
            model.addAttribute("feePercent", event.getPlatformFeePercent() != null ? event.getPlatformFeePercent() : properties.platformFeePercent());
            model.addAttribute("gstPercent", event.getTaxPercent() != null ? event.getTaxPercent() : properties.gstPercent());
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("customerName", customerName);
            model.addAttribute("mobileNumber", mobileNumber);
            model.addAttribute("email", email);
            return "checkout";
        }
    }

    @GetMapping("/checkout/gateway/{bookingReference}")
    public String hostedGatewayCheckout(@PathVariable String bookingReference,
                                        @RequestParam String orderId,
                                        Model model) {
        Booking booking = bookingRepository.findByBookingReference(bookingReference)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            return "redirect:/booking-confirmation/" + bookingReference;
        }
        Payment payment = paymentRepository.findByGatewayOrderId(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment order not found"));

        model.addAttribute("booking", booking);
        model.addAttribute("payment", payment);
        model.addAttribute("gatewayKeyId", properties.gatewayKeyId());
        model.addAttribute("pageTitle", "Secure Payment Gateway | FunWindo.com");
        return "gateway-checkout";
    }

    @GetMapping("/booking-confirmation/{bookingReference}")
    public String confirmationPage(@PathVariable String bookingReference,
                                   @RequestParam(required = false) String resent,
                                   Model model) {
        Booking booking = bookingRepository.findByBookingReference(bookingReference)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            model.addAttribute("booking", booking);
            model.addAttribute("pageTitle", "Booking Status | FunWindo.com");
            return "booking-pending-or-failed";
        }
        Payment payment = paymentRepository.findFirstByBookingIdOrderByCreatedAtDesc(booking.getId()).orElse(null);
        List<Ticket> tickets = ticketRepository.findByBookingIdOrderByIdAsc(booking.getId());

        model.addAttribute("booking", booking);
        model.addAttribute("payment", payment);
        model.addAttribute("tickets", tickets);
        model.addAttribute("resent", resent != null);
        model.addAttribute("pageTitle", "Booking Confirmed (" + booking.getBookingReference() + ") | FunWindo.com");
        return "booking-confirmation";
    }

    @PostMapping("/booking-confirmation/{bookingReference}/resend")
    public String resendConfirmation(@PathVariable String bookingReference) {
        Booking booking = bookingRepository.findByBookingReference(bookingReference)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            notificationService.sendBookingConfirmation(booking);
        }
        return "redirect:/booking-confirmation/" + bookingReference + "?resent=true";
    }

    private String validateCustomerInputs(String name, String mobile, String email, boolean termsAccepted,
                                          List<BookingService.TicketLineRequest> lines) {
        if (lines.stream().noneMatch(l -> l.quantity() > 0)) {
            return "Please select at least one ticket pass.";
        }
        if (name == null || name.trim().length() < 2 || name.trim().length() > 120) {
            return "Please enter a valid full name (minimum 2 characters).";
        }
        String cleanMobile = mobile == null ? "" : mobile.trim().replaceAll("^\\+?91", "");
        if (!INDIA_MOBILE_PATTERN.matcher(cleanMobile).matches()) {
            return "Please enter a valid 10-digit Indian mobile number starting with 6-9.";
        }
        if (email == null || !EMAIL_PATTERN.matcher(email.trim()).matches()) {
            return "Please enter a valid email address for digital ticket delivery.";
        }
        if (!termsAccepted) {
            return "Please accept the Terms & Conditions, Privacy Policy, and Cancellation Policy to proceed.";
        }
        return null;
    }
}
