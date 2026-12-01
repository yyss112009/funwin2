package com.funwindo.controller;

import com.funwindo.domain.entity.*;
import com.funwindo.domain.enums.*;
import com.funwindo.repository.*;
import com.funwindo.service.AnalyticsService;
import com.funwindo.service.AuditLogService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final ListingRepository listingRepository;
    private final TicketTypeRepository ticketTypeRepository;
    private final CategoryRepository categoryRepository;
    private final SubcategoryRepository subcategoryRepository;
    private final LocationRepository locationRepository;
    private final OrganizerRepository organizerRepository;
    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final AnalyticsService analyticsService;
    private final AuditLogService auditLogService;

    public AdminController(ListingRepository listingRepository,
                           TicketTypeRepository ticketTypeRepository,
                           CategoryRepository categoryRepository,
                           SubcategoryRepository subcategoryRepository,
                           LocationRepository locationRepository,
                           OrganizerRepository organizerRepository,
                           BookingRepository bookingRepository,
                           PaymentRepository paymentRepository,
                           RefundRepository refundRepository,
                           AnalyticsService analyticsService,
                           AuditLogService auditLogService) {
        this.listingRepository = listingRepository;
        this.ticketTypeRepository = ticketTypeRepository;
        this.categoryRepository = categoryRepository;
        this.subcategoryRepository = subcategoryRepository;
        this.locationRepository = locationRepository;
        this.organizerRepository = organizerRepository;
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.analyticsService = analyticsService;
        this.auditLogService = auditLogService;
    }

    @GetMapping("/login")
    public String loginPage() {
        return "admin/login";
    }

    @GetMapping
    public String dashboard(Model model) {
        List<Booking> allBookings = bookingRepository.findAllByOrderByCreatedAtDesc();
        long paidCount = allBookings.stream().filter(b -> b.getStatus() == BookingStatus.CONFIRMED).count();
        long pendingCount = allBookings.stream().filter(b -> b.getStatus() == BookingStatus.PENDING_PAYMENT).count();
        long failedCount = allBookings.stream().filter(b -> b.getStatus() == BookingStatus.PAYMENT_FAILED || b.getStatus() == BookingStatus.EXPIRED).count();
        long refundedCount = allBookings.stream().filter(b -> b.getStatus() == BookingStatus.REFUNDED).count();

        BigDecimal gmv = allBookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.CONFIRMED)
                .map(Booking::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalCommission = allBookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.CONFIRMED)
                .map(Booking::getCommissionAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Listing> events = listingRepository.findAllByOrderByCreatedAtDesc();

        model.addAttribute("totalBookings", allBookings.size());
        model.addAttribute("paidCount", paidCount);
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("failedCount", failedCount);
        model.addAttribute("refundedCount", refundedCount);
        model.addAttribute("gmv", gmv);
        model.addAttribute("totalCommission", totalCommission);
        model.addAttribute("events", events);
        model.addAttribute("recentBookings", allBookings.stream().limit(8).toList());
        model.addAttribute("funnel", analyticsService.getFunnelSummary());
        model.addAttribute("pageTitle", "Admin Dashboard | FunWindo.com");
        return "admin/dashboard";
    }

    // --- Category & Subcategory Management (Appendix Page 17-19: add without code deployment) ---
    @GetMapping("/categories")
    public String categories(Model model) {
        model.addAttribute("categories", categoryRepository.findAllByOrderByDisplayOrderAsc());
        model.addAttribute("subcategories", subcategoryRepository.findAllByOrderByDisplayOrderAsc());
        model.addAttribute("categoryStatuses", CategoryStatus.values());
        model.addAttribute("pageTitle", "Categories & Taxonomy | FunWindo Admin");
        return "admin/categories";
    }

    @PostMapping("/categories/save")
    public String saveCategory(@RequestParam(required = false) Long id,
                               @RequestParam String name,
                               @RequestParam String slug,
                               @RequestParam String description,
                               @RequestParam(defaultValue = "1") int displayOrder,
                               @RequestParam CategoryStatus status,
                               @RequestParam(required = false) String seoTitle,
                               Authentication auth,
                               RedirectAttributes ra) {
        Category cat = id != null ? categoryRepository.findById(id).orElse(new Category()) : new Category();
        cat.setName(name.trim());
        cat.setSlug(slug.trim().toLowerCase());
        cat.setDescription(description.trim());
        cat.setDisplayOrder(displayOrder);
        cat.setStatus(status);
        cat.setSeoTitle(seoTitle);
        categoryRepository.save(cat);
        auditLogService.record(auth.getName(), "CATEGORY_SAVE", "Category", cat.getSlug(),
                "Saved category " + cat.getName() + " with status " + cat.getStatus());
        ra.addFlashAttribute("successMessage", "Category '" + cat.getName() + "' saved.");
        return "redirect:/admin/categories";
    }

    @PostMapping("/categories/subcategory/save")
    public String saveSubcategory(@RequestParam Long categoryId,
                                  @RequestParam String name,
                                  @RequestParam String slug,
                                  @RequestParam(required = false) String description,
                                  @RequestParam(defaultValue = "1") int displayOrder,
                                  Authentication auth,
                                  RedirectAttributes ra) {
        Category cat = categoryRepository.findById(categoryId).orElseThrow();
        Subcategory sub = new Subcategory();
        sub.setCategory(cat);
        sub.setName(name.trim());
        sub.setSlug(slug.trim().toLowerCase());
        sub.setDescription(description);
        sub.setDisplayOrder(displayOrder);
        sub.setActive(true);
        subcategoryRepository.save(sub);
        auditLogService.record(auth.getName(), "SUBCATEGORY_CREATE", "Subcategory", sub.getSlug(),
                "Created subcategory " + sub.getName() + " under " + cat.getName());
        ra.addFlashAttribute("successMessage", "Subcategory '" + sub.getName() + "' added.");
        return "redirect:/admin/categories";
    }

    // --- Event / Listing Management ---
    @GetMapping("/events")
    public String events(Model model) {
        model.addAttribute("events", listingRepository.findAllByOrderByCreatedAtDesc());
        model.addAttribute("categories", categoryRepository.findAllByOrderByDisplayOrderAsc());
        model.addAttribute("subcategories", subcategoryRepository.findAllByOrderByDisplayOrderAsc());
        model.addAttribute("locations", locationRepository.findByActiveTrueOrderByLocalityAsc());
        model.addAttribute("organizers", organizerRepository.findAllByOrderByBrandNameAsc());
        model.addAttribute("bookingTypes", BookingType.values());
        model.addAttribute("statuses", ListingStatus.values());
        model.addAttribute("pageTitle", "Event & Listing Management | FunWindo Admin");
        return "admin/events";
    }

    @GetMapping("/events/edit/{id}")
    public String editEventForm(@PathVariable Long id, Model model) {
        Listing event = listingRepository.findById(id).orElseThrow();
        model.addAttribute("editEvent", event);
        model.addAttribute("events", listingRepository.findAllByOrderByCreatedAtDesc());
        model.addAttribute("categories", categoryRepository.findAllByOrderByDisplayOrderAsc());
        model.addAttribute("subcategories", subcategoryRepository.findAllByOrderByDisplayOrderAsc());
        model.addAttribute("locations", locationRepository.findByActiveTrueOrderByLocalityAsc());
        model.addAttribute("organizers", organizerRepository.findAllByOrderByBrandNameAsc());
        model.addAttribute("bookingTypes", BookingType.values());
        model.addAttribute("statuses", ListingStatus.values());
        model.addAttribute("pageTitle", "Edit Event — " + event.getTitle() + " | FunWindo Admin");
        return "admin/events";
    }

    @PostMapping("/events/save")
    public String saveEvent(@RequestParam(required = false) Long id,
                            @RequestParam String title,
                            @RequestParam String slug,
                            @RequestParam String shortDescription,
                            @RequestParam String fullDescription,
                            @RequestParam Long categoryId,
                            @RequestParam(required = false) Long subcategoryId,
                            @RequestParam BookingType bookingType,
                            @RequestParam Long organizerId,
                            @RequestParam Long locationId,
                            @RequestParam String venueName,
                            @RequestParam String fullAddress,
                            @RequestParam(required = false) String mapUrl,
                            @RequestParam(required = false) String parkingAndAccessInfo,
                            @RequestParam(required = false) String entryGateInstructions,
                            @RequestParam LocalDate eventDate,
                            @RequestParam LocalTime startTime,
                            @RequestParam LocalTime endTime,
                            @RequestParam ListingStatus status,
                            @RequestParam(defaultValue = "false") boolean featured,
                            @RequestParam(defaultValue = "/images/poster-rooftop.svg") String posterUrl,
                            @RequestParam(required = false) String highlightsText,
                            @RequestParam(required = false) String rulesText,
                            @RequestParam(required = false) String cancellationPolicyText,
                            @RequestParam(required = false) String seoTitle,
                            @RequestParam(required = false) String seoDescription,
                            Authentication auth,
                            RedirectAttributes ra) {
        Listing l = id != null ? listingRepository.findById(id).orElse(new Listing()) : new Listing();
        l.setTitle(title.trim());
        l.setSlug(slug.trim().toLowerCase().replaceAll("[^a-z0-9-]", "-"));
        l.setShortDescription(shortDescription.trim());
        l.setFullDescription(fullDescription.trim());
        l.setCategory(categoryRepository.findById(categoryId).orElseThrow());
        l.setSubcategory(subcategoryId != null ? subcategoryRepository.findById(subcategoryId).orElse(null) : null);
        l.setBookingType(bookingType);
        l.setOrganizer(organizerRepository.findById(organizerId).orElseThrow());
        l.setLocation(locationRepository.findById(locationId).orElseThrow());
        l.setVenueName(venueName.trim());
        l.setFullAddress(fullAddress.trim());
        l.setMapUrl(mapUrl);
        l.setParkingAndAccessInfo(parkingAndAccessInfo);
        l.setEntryGateInstructions(entryGateInstructions);
        l.setEventDate(eventDate);
        l.setStartTime(startTime);
        l.setEndTime(endTime);
        l.setStatus(status);
        l.setFeatured(featured);
        l.setPosterUrl(posterUrl.isBlank() ? "/images/poster-rooftop.svg" : posterUrl.trim());
        l.setHighlightsText(highlightsText);
        l.setRulesText(rulesText);
        l.setCancellationPolicyText(cancellationPolicyText);
        l.setSeoTitle(seoTitle != null && !seoTitle.isBlank() ? seoTitle : title + " | FunWindo.com");
        l.setSeoDescription(seoDescription != null && !seoDescription.isBlank() ? seoDescription : shortDescription);
        l.setOgImageUrl(l.getPosterUrl());
        l.setUpdatedAt(Instant.now());

        Listing saved = listingRepository.save(l);
        auditLogService.record(auth.getName(), id == null ? "EVENT_CREATE" : "EVENT_UPDATE",
                "Listing", String.valueOf(saved.getId()),
                "Saved listing '" + saved.getTitle() + "' (" + saved.getStatus() + ")");
        ra.addFlashAttribute("successMessage", "Event '" + saved.getTitle() + "' saved successfully.");
        return "redirect:/admin/events/" + saved.getId() + "/tickets";
    }

    @PostMapping("/events/{id}/status")
    public String updateEventStatus(@PathVariable Long id,
                                    @RequestParam ListingStatus status,
                                    Authentication auth,
                                    RedirectAttributes ra) {
        Listing l = listingRepository.findById(id).orElseThrow();
        ListingStatus prev = l.getStatus();
        l.setStatus(status);
        l.setUpdatedAt(Instant.now());
        listingRepository.save(l);
        auditLogService.record(auth.getName(), "EVENT_STATUS_CHANGE", "Listing", String.valueOf(id),
                "Changed status of '" + l.getTitle() + "' from " + prev + " to " + status);
        ra.addFlashAttribute("successMessage", "Updated status to " + status.getDisplayLabel());
        return "redirect:/admin/events";
    }

    // --- Ticket Management ---
    @GetMapping("/events/{id}/tickets")
    public String manageTickets(@PathVariable Long id, Model model) {
        Listing event = listingRepository.findById(id).orElseThrow();
        model.addAttribute("event", event);
        model.addAttribute("tickets", ticketTypeRepository.findByListingIdOrderByPriceAsc(id));
        model.addAttribute("pageTitle", "Ticket Management — " + event.getTitle());
        return "admin/tickets";
    }

    @PostMapping("/events/{id}/tickets/save")
    public String saveTicketType(@PathVariable Long id,
                                 @RequestParam(required = false) Long ticketTypeId,
                                 @RequestParam String sku,
                                 @RequestParam String name,
                                 @RequestParam String categoryGroup,
                                 @RequestParam BigDecimal price,
                                 @RequestParam int totalInventory,
                                 @RequestParam(defaultValue = "1") int minPerOrder,
                                 @RequestParam(defaultValue = "10") int maxPerOrder,
                                 @RequestParam(required = false) String inclusions,
                                 @RequestParam(defaultValue = "true") boolean active,
                                 Authentication auth,
                                 RedirectAttributes ra) {
        Listing event = listingRepository.findById(id).orElseThrow();
        TicketType tt = ticketTypeId != null
                ? ticketTypeRepository.findById(ticketTypeId).orElse(new TicketType())
                : new TicketType();
        int delta = ticketTypeId != null ? (totalInventory - tt.getTotalInventory()) : totalInventory;
        tt.setListing(event);
        tt.setSku(sku.trim().toUpperCase());
        tt.setName(name.trim());
        tt.setCategoryGroup(categoryGroup);
        tt.setPrice(price);
        tt.setTotalInventory(totalInventory);
        if (ticketTypeId == null) {
            tt.setRemainingInventory(totalInventory);
        } else {
            tt.setRemainingInventory(Math.max(0, tt.getRemainingInventory() + delta));
        }
        tt.setMinPerOrder(minPerOrder);
        tt.setMaxPerOrder(maxPerOrder);
        tt.setInclusions(inclusions);
        tt.setActive(active);
        ticketTypeRepository.save(tt);

        auditLogService.record(auth.getName(), "TICKET_TYPE_SAVE", "TicketType", tt.getSku(),
                "Saved ticket '" + tt.getName() + "' INR " + tt.getPrice() + ", Inventory: " + tt.getTotalInventory());
        ra.addFlashAttribute("successMessage", "Ticket type '" + tt.getName() + "' saved.");
        return "redirect:/admin/events/" + id + "/tickets";
    }
}
