package com.funwindo.controller;

import com.funwindo.config.FunWindoProperties;
import com.funwindo.domain.entity.Category;
import com.funwindo.domain.entity.Listing;
import com.funwindo.domain.entity.PolicyDocument;
import com.funwindo.domain.entity.TicketType;
import com.funwindo.domain.enums.CategoryStatus;
import com.funwindo.domain.enums.ListingStatus;
import com.funwindo.repository.*;
import com.funwindo.service.AnalyticsService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Controller
public class PublicController {

    private static final List<ListingStatus> PUBLIC_STATUSES = List.of(
            ListingStatus.BOOKING_OPEN,
            ListingStatus.SOLD_OUT,
            ListingStatus.COMING_SOON,
            ListingStatus.BOOKING_CLOSED
    );

    private final ListingRepository listingRepository;
    private final SubcategoryRepository subcategoryRepository;
    private final LocationRepository locationRepository;
    private final CategoryRepository categoryRepository;
    private final PolicyDocumentRepository policyDocumentRepository;
    private final AnalyticsService analyticsService;
    private final FunWindoProperties properties;

    public PublicController(ListingRepository listingRepository,
                            SubcategoryRepository subcategoryRepository,
                            LocationRepository locationRepository,
                            CategoryRepository categoryRepository,
                            PolicyDocumentRepository policyDocumentRepository,
                            AnalyticsService analyticsService,
                            FunWindoProperties properties) {
        this.listingRepository = listingRepository;
        this.subcategoryRepository = subcategoryRepository;
        this.locationRepository = locationRepository;
        this.categoryRepository = categoryRepository;
        this.policyDocumentRepository = policyDocumentRepository;
        this.analyticsService = analyticsService;
        this.properties = properties;
    }

    @GetMapping("/")
    public String home(Model model) {
        List<Listing> allPublic = listingRepository.findByStatusInOrderByFeaturedDescCreatedAtDesc(PUBLIC_STATUSES);
        List<Listing> featured = allPublic.stream().limit(8).toList();

        model.addAttribute("featuredEvents", featured);
        model.addAttribute("subcategories", subcategoryRepository.findByCategorySlugAndActiveTrueOrderByDisplayOrderAsc("events"));
        model.addAttribute("categories", categoryRepository.findAllByOrderByDisplayOrderAsc());
        model.addAttribute("pageTitle", "FUNWINDO.COM | Luxury Is Finding You. | Celebrate New Year 2027 in Style!");
        model.addAttribute("metaDescription", "Discover Pune's DJ nights, rooftop celebrations, resort parties and live music events for 31 December 2026.");
        model.addAttribute("canonicalUrl", properties.baseUrl() + "/");

        analyticsService.track("page_view", null, null, "home", null);
        return "home";
    }

    @GetMapping({"/new-year-pune", "/events", "/destinations/{city}"})
    public String eventsListing(@PathVariable(required = false) String city,
                                @RequestParam(required = false) String location,
                                @RequestParam(required = false) String eventType,
                                @RequestParam(required = false) String ticketType,
                                @RequestParam(required = false) BigDecimal minPrice,
                                @RequestParam(required = false) BigDecimal maxPrice,
                                @RequestParam(required = false) LocalDate date,
                                @RequestParam(required = false, defaultValue = "recommended") String sort,
                                Model model) {

        String effectiveLocation = (location != null && !location.isBlank()) ? location : city;
        List<Listing> listings = listingRepository.findByStatusInOrderByFeaturedDescCreatedAtDesc(PUBLIC_STATUSES);

        List<Listing> filtered = listings.stream()
                .filter(l -> effectiveLocation == null || effectiveLocation.isBlank()
                        || l.getLocation().getSlug().equalsIgnoreCase(effectiveLocation)
                        || (effectiveLocation.equalsIgnoreCase("pune") && l.getLocation().getCity().equalsIgnoreCase("Pune")))
                .filter(l -> eventType == null || eventType.isBlank()
                        || (l.getSubcategory() != null && l.getSubcategory().getSlug().equalsIgnoreCase(eventType)))
                .filter(l -> ticketType == null || ticketType.isBlank()
                        || l.getTicketTypes().stream().anyMatch(t -> t.isActive() && t.getCategoryGroup().equalsIgnoreCase(ticketType)))
                .filter(l -> minPrice == null || l.getStartingPrice().compareTo(minPrice) >= 0)
                .filter(l -> maxPrice == null || l.getStartingPrice().compareTo(maxPrice) <= 0)
                .filter(l -> date == null || (l.getEventDate() != null && l.getEventDate().equals(date)))
                .toList();

        Comparator<Listing> comparator = switch (sort) {
            case "price_asc" -> Comparator.comparing(Listing::getStartingPrice);
            case "newest" -> Comparator.comparing(Listing::getCreatedAt).reversed();
            default -> Comparator.comparing(Listing::isFeatured).reversed()
                    .thenComparing(l -> l.getStatus() == ListingStatus.BOOKING_OPEN ? 0 : 1)
                    .thenComparing(Listing::getStartingPrice);
        };
        filtered = filtered.stream().sorted(comparator).toList();

        model.addAttribute("events", filtered);
        model.addAttribute("locations", locationRepository.findByActiveTrueOrderByLocalityAsc());
        model.addAttribute("subcategories", subcategoryRepository.findByCategorySlugAndActiveTrueOrderByDisplayOrderAsc("events"));
        model.addAttribute("selectedLocation", effectiveLocation != null ? effectiveLocation : "");
        model.addAttribute("selectedEventType", eventType != null ? eventType : "");
        model.addAttribute("selectedTicketType", ticketType != null ? ticketType : "");
        model.addAttribute("minPrice", minPrice);
        model.addAttribute("maxPrice", maxPrice);
        model.addAttribute("selectedDate", date);
        model.addAttribute("selectedSort", sort);

        model.addAttribute("pageTitle", "Find Your New Year Party in Pune! | 31 December 2026 | FunWindo.com");
        model.addAttribute("metaDescription", "Explore authorized New Year 2027 celebrations happening on 31 December 2026 across Pune, Hinjawadi, Wakad, Baner and Viman Nagar.");
        model.addAttribute("canonicalUrl", properties.baseUrl() + "/new-year-pune");

        analyticsService.track("event_list_view", null, null, effectiveLocation, null);
        return "events-list";
    }

    @GetMapping("/events/{slug}")
    public String eventDetails(@PathVariable String slug,
                               @RequestParam(required = false) String utm_source,
                               @RequestParam(required = false) String utm_medium,
                               @RequestParam(required = false) String utm_campaign,
                               HttpSession session,
                               Model model) {
        Listing event = listingRepository.findBySlug(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        if (!PUBLIC_STATUSES.contains(event.getStatus())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Event is not published");
        }

        if (utm_source != null && !utm_source.isBlank()) session.setAttribute("utm_source", utm_source);
        if (utm_medium != null && !utm_medium.isBlank()) session.setAttribute("utm_medium", utm_medium);
        if (utm_campaign != null && !utm_campaign.isBlank()) session.setAttribute("utm_campaign", utm_campaign);

        List<TicketType> activeTickets = event.getTicketTypes().stream()
                .filter(TicketType::isActive)
                .toList();

        String canonicalUrl = properties.baseUrl() + "/events/" + event.getSlug();
        String waShareMessage = "Check out " + event.getTitle() + " on 31 Dec 2026 at "
                + event.getVenueName() + ", " + event.getLocation().getLocality()
                + ". Book passes on FunWindo: " + canonicalUrl;

        model.addAttribute("event", event);
        model.addAttribute("tickets", activeTickets);
        model.addAttribute("canonicalUrl", canonicalUrl);
        model.addAttribute("waShareMessage", waShareMessage);
        model.addAttribute("pageTitle", event.getSeoTitle() != null ? event.getSeoTitle() : event.getTitle() + " | FunWindo.com");
        model.addAttribute("metaDescription", event.getSeoDescription() != null ? event.getSeoDescription() : event.getShortDescription());
        model.addAttribute("ogImage", properties.baseUrl() + (event.getOgImageUrl() != null ? event.getOgImageUrl() : event.getPosterUrl()));

        analyticsService.track("event_view", event.getId(), null,
                utm_source != null ? utm_source : (String) session.getAttribute("utm_source"), null);
        return "event-details";
    }

    @GetMapping({"/stays", "/adventure", "/experiences"})
    public String futureCategoryComingSoon(jakarta.servlet.http.HttpServletRequest request, Model model) {
        String slug = request.getRequestURI().replace("/", "");
        Category cat = categoryRepository.findBySlug(slug).orElse(null);
        if (cat != null && cat.getStatus() == CategoryStatus.ACTIVE) {
            return "redirect:/new-year-pune";
        }
        model.addAttribute("category", cat);
        model.addAttribute("pageTitle", (cat != null ? cat.getName() : "Category") + " — Coming Soon | FunWindo.com");
        return "coming-soon";
    }

    @GetMapping("/about-contact")
    public String aboutContact(Model model) {
        model.addAttribute("pageTitle", "About & Customer Support | FunWindo.com");
        model.addAttribute("metaDescription", "About FunWindo.com — Luxury Is Finding You. Event partnerships, customer support and contact details.");
        return "about-contact";
    }

    @GetMapping("/policies/{slug}")
    public String viewPolicy(@PathVariable String slug, Model model) {
        PolicyDocument policy = policyDocumentRepository.findBySlug(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Policy not found"));
        model.addAttribute("policy", policy);
        model.addAttribute("pageTitle", policy.getTitle() + " | FunWindo.com");
        return "policy";
    }
}
