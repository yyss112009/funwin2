package com.funwindo.config;

import com.funwindo.domain.entity.*;
import com.funwindo.domain.enums.*;
import com.funwindo.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Seeds illustrative Pune New Year 2027 demo data when the database is empty.
 * All listings, ticket prices, inventory, categories, policies, and commission terms
 * are stored in the database and remain 100% editable via the Admin Panel.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private final CategoryRepository categoryRepository;
    private final SubcategoryRepository subcategoryRepository;
    private final LocationRepository locationRepository;
    private final OrganizerRepository organizerRepository;
    private final ListingRepository listingRepository;
    private final TicketTypeRepository ticketTypeRepository;
    private final AdminUserRepository adminUserRepository;
    private final PolicyDocumentRepository policyDocumentRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(CategoryRepository categoryRepository,
                           SubcategoryRepository subcategoryRepository,
                           LocationRepository locationRepository,
                           OrganizerRepository organizerRepository,
                           ListingRepository listingRepository,
                           TicketTypeRepository ticketTypeRepository,
                           AdminUserRepository adminUserRepository,
                           PolicyDocumentRepository policyDocumentRepository,
                           PasswordEncoder passwordEncoder) {
        this.categoryRepository = categoryRepository;
        this.subcategoryRepository = subcategoryRepository;
        this.locationRepository = locationRepository;
        this.organizerRepository = organizerRepository;
        this.listingRepository = listingRepository;
        this.ticketTypeRepository = ticketTypeRepository;
        this.adminUserRepository = adminUserRepository;
        this.policyDocumentRepository = policyDocumentRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (adminUserRepository.count() == 0) {
            seedAdminUsers();
        }
        if (policyDocumentRepository.count() == 0) {
            seedPolicies();
        }
        if (categoryRepository.count() > 0) {
            return;
        }

        // 1. Categories (Events active for Launch; Stays, Adventure, Experiences prepared as COMING_SOON)
        Category eventsCat = saveCategory("events", "Events",
                "DJ and nightclub parties, rooftop celebrations, resort parties and live music.",
                "sparkles", 1, CategoryStatus.ACTIVE,
                "Pune New Year 2027 Events | FunWindo",
                "Discover authorized New Year celebrations happening on 31 December 2026 in Pune.");
        saveCategory("stays", "Stays",
                "Hotels, resorts, villas, farmhouses and weekend stay packages.",
                "building", 2, CategoryStatus.COMING_SOON,
                "Luxury Stays | FunWindo", "Coming soon: curated resorts, villas and weekend stays.");
        saveCategory("adventure", "Adventure",
                "Trekking, camping, water sports and guided outdoor experiences.",
                "compass", 3, CategoryStatus.COMING_SOON,
                "Adventure Experiences | FunWindo", "Coming soon: guided outdoor adventures and tours.");
        saveCategory("experiences", "Experiences",
                "Dining experiences, romantic dinners, wellness, spa and curated packages.",
                "star", 4, CategoryStatus.COMING_SOON,
                "Curated Experiences | FunWindo", "Coming soon: bespoke dining, spa and celebration packages.");

        // 2. Four Event Subcategories from Brief Page 4
        Subcategory djSub = saveSubcategory(eventsCat, "dj-nightclub", "DJ & Nightclub Parties",
                "High-energy DJ lineups, club sound systems and midnight countdowns.", 1);
        Subcategory rooftopSub = saveSubcategory(eventsCat, "rooftop", "Rooftop Celebrations",
                "Open-air skyline lounges, curated dining and midnight fireworks.", 2);
        Subcategory resortSub = saveSubcategory(eventsCat, "resort-farmhouse", "Resort & Farmhouse Parties",
                "Poolside stages, lawn celebrations and full-night festivities.", 3);
        Subcategory liveSub = saveSubcategory(eventsCat, "live-music", "Live Music & Entertainment",
                "Live bands, acoustic sessions and concert-style New Year galas.", 4);

        // 3. Configured Pune Localities from Brief Page 5
        Location locPune = saveLocation("Pune", "Pune", "pune");
        Location locHinjawadi = saveLocation("Pune", "Hinjawadi", "hinjawadi");
        Location locWakad = saveLocation("Pune", "Wakad", "wakad");
        Location locBaner = saveLocation("Pune", "Baner", "baner");
        Location locVimanNagar = saveLocation("Pune", "Viman Nagar", "viman-nagar");

        // 4. Organizers (with written authorization & commission config)
        Organizer org1 = saveOrganizer("Skyline Hospitality & Events LLP", "Skyline Pune Collective",
                "Rohan Kulkarni", "events@skylinepune.example", "+919822001101",
                "AUTH-NY27-001", new BigDecimal("12.00"), "HDFC ****4821", "27AABCS1429B1Z5");
        Organizer org2 = saveOrganizer("Deccan Groove Entertainment Pvt Ltd", "Deccan Groove Live",
                "Ananya Deshmukh", "bookings@deccangroove.example", "+919822002202",
                "AUTH-NY27-002", new BigDecimal("15.00"), "ICICI ****9034", "27AABCD8821K1Z9");
        Organizer org3 = saveOrganizer("Sahyadri Retreat & Resort Experiences", "Sahyadri Retreats",
                "Vikram Joshi", "desk@sahyadriretreats.example", "+919822003303",
                "AUTH-NY27-003", new BigDecimal("10.00"), "SBI ****6172", "27AABCR5190M1Z2");

        LocalDate nyeDate = LocalDate.of(2026, 12, 31);

        // 5. Six Featured Pune New Year 2027 Events (using illustrative ticket categories & sample pricing from Page 6)
        Listing e1 = createListing(
                "midnight-lumiere-rooftop-baner",
                "Midnight Lumiere Rooftop Gala 2027",
                "Skyline open-air countdown in Baner featuring signature house sets, gourmet buffet and midnight celebration.",
                "Welcome 2027 under the stars at Baner's premier rooftop deck. Designed for couples and curated groups seeking an elevated New Year's Eve with panoramic city views, live percussion, and a synchronized midnight countdown.",
                eventsCat, rooftopSub, org1, locBaner,
                "Aurelia SkyDeck, Baner",
                "Level 12, Aurelia Terrace, Baner High Street, Pune 411045",
                "https://maps.google.com/?q=Baner+Pune",
                "Complimentary valet parking available at Main Lobby Gate B.",
                "Present QR pass at Rooftop Express Lift Desk. Gates open at 20:00.",
                nyeDate, LocalTime.of(20, 0), LocalTime.of(1, 30),
                ListingStatus.BOOKING_OPEN, true, "/images/poster-rooftop.svg",
                "Open-air Rooftop Countdown|Curated DJ & Live Percussion Set|Gala Dinner & Starters Included|Dedicated VIP Lounge Zone",
                "21+ only for bar access; valid Government Photo ID mandatory|Smart festive attire required|No outside food, beverages or sharp items|Re-entry strictly restricted after midnight"
        );
        addTicket(e1, "FW-MLR-SGL", "Single Pass (Illustrative)", "Single", "750", 120, 1, 8, "Entry for 1 guest + welcome beverage");
        addTicket(e1, "FW-MLR-CPL", "Couple Pass (Illustrative)", "Couple", "1499", 80, 1, 5, "Entry for 1 couple + gala buffet access");
        addTicket(e1, "FW-MLR-GRP", "Group of 4 Pass (Illustrative)", "Group", "2799", 40, 1, 4, "Entry for 4 guests + reserved cocktail zone");
        addTicket(e1, "FW-MLR-VIP", "VIP Sky Lounge Pass (Illustrative)", "VIP", "3999", 25, 1, 4, "Priority entry + VIP deck seating + curated hospitality");

        Listing e2 = createListing(
                "pulse-neon-dj-night-viman-nagar",
                "Pulse Neon DJ & Nightclub Countdown",
                "High-voltage EDM, Bollywood & commercial DJ lineup in Viman Nagar with laser production and confetti drop.",
                "Step into Pune's most energetic nightclub countdown at Viman Nagar. Featuring back-to-back sets from resident and guest DJs, concert-grade acoustics, LED stage visuals, and an unforgettable 2027 midnight drop.",
                eventsCat, djSub, org2, locVimanNagar,
                "Club Eclipse Arena, Viman Nagar",
                "Phoenix Marketcity East Wing, Viman Nagar, Pune 411014",
                "https://maps.google.com/?q=Viman+Nagar+Pune",
                "Multi-level basement mall parking accessible via East Gate.",
                "Digital QR validation at Main Club Entrance before 23:30.",
                nyeDate, LocalTime.of(21, 0), LocalTime.of(2, 0),
                ListingStatus.BOOKING_OPEN, true, "/images/poster-dj.svg",
                "3 Headline Club DJs|EDM, Hip-Hop & Bollywood Countdown|360-Degree Laser & Visual Production|Midnight Confetti Cannon Drop",
                "Age 21+ strictly enforced with original Aadhaar/Passport/DL|Club dress code applies (closed footwear mandatory)|Zero tolerance for prohibited substances|Bag check at security gate"
        );
        addTicket(e2, "FW-PND-SGL", "Single Club Pass (Illustrative)", "Single", "750", 200, 1, 10, "General dance floor access for 1 guest");
        addTicket(e2, "FW-PND-CPL", "Couple Club Pass (Illustrative)", "Couple", "1499", 100, 1, 5, "General dance floor access for 2 guests");
        addTicket(e2, "FW-PND-VIP", "VIP Backstage Pass (Illustrative)", "VIP", "3999", 30, 1, 4, "Elevated VIP stage deck + express lane entry");
        addTicket(e2, "FW-PND-TBL", "VIP Table Package for 6 (Illustrative)", "Table Package", "14999", 8, 1, 2, "Reserved private table for 6 + dedicated steward");

        Listing e3 = createListing(
                "emerald-palms-resort-bash-hinjawadi",
                "Emerald Palms Poolside Resort Bash",
                "Sprawling resort & farmhouse lawn celebration in Hinjawadi with poolside DJ stage, bonfire and gala feast.",
                "Escape the city rush for a lavish New Year's Eve resort celebration in Hinjawadi. Enjoy dual-stage music by the pool, curated festive dining counters, illuminated lawn cabanas, and family-friendly hospitality.",
                eventsCat, resortSub, org3, locHinjawadi,
                "Emerald Palms Resort & Lawns, Hinjawadi",
                "Phase 2 Boulevard, Hinjawadi IT Park, Pune 411057",
                "https://maps.google.com/?q=Hinjawadi+Pune",
                "Dedicated resort parking lot for 350+ vehicles.",
                "Wristband exchange upon QR scan at Resort Main Arch.",
                nyeDate, LocalTime.of(19, 30), LocalTime.of(1, 0),
                ListingStatus.BOOKING_OPEN, true, "/images/poster-resort.svg",
                "Poolside Stage & Illuminated Lawn|Live DJ + Acoustic Bonfire Zone|Multi-Cuisine Gala Buffet|Dedicated Family & Couple Sections",
                "Valid photo ID mandatory for all adult attendees|Pool entry is restricted for safety during night event|Outside alcohol or fireworks strictly prohibited|Wheelchair accessible pathways available"
        );
        addTicket(e3, "FW-EPR-SGL", "Single Lawn Pass (Illustrative)", "Single", "750", 180, 1, 10, "Lawn & stage entry + gala dinner");
        addTicket(e3, "FW-EPR-CPL", "Couple Poolside Pass (Illustrative)", "Couple", "1499", 90, 1, 5, "Couple entry + poolside dining access");
        addTicket(e3, "FW-EPR-GRP", "Group of 4 Resort Pass (Illustrative)", "Group", "2799", 45, 1, 4, "Admission for 4 guests + reserved lawn seating");

        Listing e4 = createListing(
                "symphony-under-stars-live-wakad",
                "Symphony Under Stars — Live Band Gala",
                "Soulful live music, Sufi-rock fusion band and acoustic showcase under festive lights in Wakad.",
                "Celebrate New Year 2027 with live concert energy in Wakad. Featuring Pune's celebrated 7-piece live fusion band, interactive crowd sing-alongs, artisan food stalls, and a warm midnight countdown.",
                eventsCat, liveSub, org2, locWakad,
                "Courtyard Amphitheatre, Wakad",
                "Wakad-Baner Connector Road, Wakad, Pune 411057",
                "https://maps.google.com/?q=Wakad+Pune",
                "On-site paid & valet parking available at Gate 1.",
                "Scan QR at Amphitheatre North Gate. Seating is first-come within tier.",
                nyeDate, LocalTime.of(19, 0), LocalTime.of(0, 45),
                ListingStatus.BOOKING_OPEN, true, "/images/poster-livemusic.svg",
                "7-Piece Live Fusion Band|Sufi, Retro & Indie Rock Setlist|Open-Air Amphitheatre Acoustics|Curated Food & Beverage Pavilions",
                "All-ages family-friendly event; children under 5 free|Carry valid ID matching booking name|No professional cameras or drones without organizer permit|Gates close for entry at 23:45"
        );
        addTicket(e4, "FW-SUS-SGL", "Single Concert Pass (Illustrative)", "Single", "750", 150, 1, 8, "Amphitheatre general seating/standing access");
        addTicket(e4, "FW-SUS-CPL", "Couple Concert Pass (Illustrative)", "Couple", "1499", 75, 1, 4, "Entry for 2 guests in front viewing zone");
        addTicket(e4, "FW-SUS-VIP", "VIP Front Lounge (Illustrative)", "VIP", "3999", 20, 1, 4, "Front-row lounge seating + hospitality tray");

        Listing e5 = createListing(
                "velvet-crown-masquerade-pune",
                "Velvet Crown Royal Masquerade 2027",
                "Black-and-gold luxury New Year gala in central Pune with masquerade theme, live saxophone & DJ.",
                "Indulge in timeless elegance at Pune's signature black-and-gold masquerade ball. Expect red-carpet welcome, live saxophone accompaniment with deep house DJs, gourmet plated courses, and sparkling midnight toast.",
                eventsCat, rooftopSub, org1, locPune,
                "The Crown Ballroom & Terrace, Pune",
                "Bund Garden Road, Central Pune 411001",
                "https://maps.google.com/?q=Bund+Garden+Pune",
                "Complimentary hotel valet service at Portico.",
                "Formal black-and-gold attire; QR verification at Ballroom Concierge.",
                nyeDate, LocalTime.of(20, 30), LocalTime.of(1, 30),
                ListingStatus.BOOKING_OPEN, true, "/images/poster-masquerade.svg",
                "Complimentary Masquerade Mask on Entry|Live Saxophone + Deep House DJ|Luxury 5-Course Gala Spread|Midnight Champagne Toast Experience",
                "21+ age requirement|Formal / Semi-formal festive attire enforced|Valid photo ID required at concierge|Strictly non-transferable once checked in"
        );
        addTicket(e5, "FW-VCM-CPL", "Couple Gala Pass (Illustrative)", "Couple", "1499", 60, 1, 4, "Masquerade entry for 2 + gala dinner");
        addTicket(e5, "FW-VCM-VIP", "VIP Royal Lounge (Illustrative)", "VIP", "3999", 20, 1, 4, "Private balcony seating + premium hospitality");
        addTicket(e5, "FW-VCM-TBL", "Royal Table Package (Illustrative)", "Table Package", "11999", 6, 1, 2, "Reserved table for 4 + dedicated butler service");

        Listing e6 = createListing(
                "sahyadri-moonlight-farmhouse-baner",
                "Sahyadri Moonlight Farmhouse Soiree",
                "Intimate boutique farmhouse celebration near Baner hills — limited capacity luxury gathering.",
                "A boutique New Year celebration crafted for close-knit groups looking for curated music, starlit bonfires, and serene hillside ambience.",
                eventsCat, resortSub, org3, locBaner,
                "Hillcrest Farmhouse Estate, Baner",
                "Pashan-Baner Link Lane, Baner, Pune 411045",
                "https://maps.google.com/?q=Baner+Hills+Pune",
                "Private estate parking within premises.",
                "Entry strictly by verified digital QR pass.",
                nyeDate, LocalTime.of(20, 0), LocalTime.of(1, 30),
                ListingStatus.COMING_SOON, true, "/images/poster-vip.svg",
                "Boutique Limited-Capacity Gathering|Acoustic & Melodic Techno Sets|Artisanal Grazing Tables|Starlit Courtyard",
                "Booking opens upon final organizer inventory confirmation|21+ event with mandatory ID check"
        );
        addTicket(e6, "FW-SMF-GRP", "Group of 4 Pass (Illustrative)", "Group", "2799", 25, 1, 2, "Entry for 4 guests + bonfire lounge");

        Listing e7 = createListing(
                "midnight-velvet-club-hinjawadi",
                "Midnight Velvet Exclusive Club Night",
                "Ultra-exclusive Hinjawadi club edition with guest international DJ showcase.",
                "High-demand club showcase in Hinjawadi Phase 1. First phase passes are fully allocated.",
                eventsCat, djSub, org2, locHinjawadi,
                "Velvet Vault Club, Hinjawadi",
                "Phase 1 Commercial Plaza, Hinjawadi, Pune 411057",
                "https://maps.google.com/?q=Hinjawadi+Phase+1+Pune",
                "Basement valet parking available.",
                "Pre-booked passes only; no walk-in tickets.",
                nyeDate, LocalTime.of(21, 0), LocalTime.of(2, 0),
                ListingStatus.SOLD_OUT, false, "/images/poster-dj.svg",
                "Guest International DJ Showcase|VIP Bottle Service Zones|Full Club Laser Array",
                "21+ only|Original Government ID mandatory|Sold out for Phase 1"
        );
        addTicket(e7, "FW-MVC-SGL", "Single Early Pass (Illustrative)", "Single", "750", 100, 1, 6, "General entry (sold out)");
        // Zero remaining inventory to demonstrate accurate Sold Out state
        e7.getTicketTypes().forEach(t -> t.setRemainingInventory(0));
        listingRepository.save(e7);
    }

    private Category saveCategory(String slug, String name, String desc, String icon, int order,
                                  CategoryStatus status, String seoTitle, String seoDesc) {
        Category c = new Category();
        c.setSlug(slug);
        c.setName(name);
        c.setDescription(desc);
        c.setIcon(icon);
        c.setDisplayOrder(order);
        c.setStatus(status);
        c.setSeoTitle(seoTitle);
        c.setSeoDescription(seoDesc);
        return categoryRepository.save(c);
    }

    private Subcategory saveSubcategory(Category cat, String slug, String name, String desc, int order) {
        Subcategory s = new Subcategory();
        s.setCategory(cat);
        s.setSlug(slug);
        s.setName(name);
        s.setDescription(desc);
        s.setDisplayOrder(order);
        s.setActive(true);
        return subcategoryRepository.save(s);
    }

    private Location saveLocation(String city, String locality, String slug) {
        Location l = new Location();
        l.setCity(city);
        l.setLocality(locality);
        l.setSlug(slug);
        l.setActive(true);
        return locationRepository.save(l);
    }

    private Organizer saveOrganizer(String legalName, String brandName, String contactName,
                                    String email, String phone, String authRef,
                                    BigDecimal commission, String bankMasked, String gst) {
        Organizer o = new Organizer();
        o.setLegalName(legalName);
        o.setBrandName(brandName);
        o.setAuthorizedContactName(contactName);
        o.setContactEmail(email);
        o.setContactPhone(phone);
        o.setAuthorizationStatus(AuthorizationStatus.AUTHORIZED);
        o.setWrittenAuthorizationRef(authRef);
        o.setCommissionRatePercent(commission);
        o.setKycStatus("VERIFIED");
        o.setSettlementBankMasked(bankMasked);
        o.setGstNumber(gst);
        return organizerRepository.save(o);
    }

    private Listing createListing(String slug, String title, String shortDesc, String fullDesc,
                                  Category cat, Subcategory sub, Organizer org, Location loc,
                                  String venue, String address, String mapUrl,
                                  String parking, String gateInstr,
                                  LocalDate date, LocalTime start, LocalTime end,
                                  ListingStatus status, boolean featured, String posterUrl,
                                  String highlights, String rules) {
        Listing l = new Listing();
        l.setSlug(slug);
        l.setTitle(title);
        l.setShortDescription(shortDesc);
        l.setFullDescription(fullDesc);
        l.setCategory(cat);
        l.setSubcategory(sub);
        l.setBookingType(BookingType.FIXED_TICKET);
        l.setOrganizer(org);
        l.setLocation(loc);
        l.setVenueName(venue);
        l.setFullAddress(address);
        l.setMapUrl(mapUrl);
        l.setParkingAndAccessInfo(parking);
        l.setEntryGateInstructions(gateInstr);
        l.setEventDate(date);
        l.setStartTime(start);
        l.setEndTime(end);
        l.setStatus(status);
        l.setFeatured(featured);
        l.setPosterUrl(posterUrl);
        l.setHighlightsText(highlights);
        l.setRulesText(rules);
        l.setCancellationPolicyText("Tickets are non-cancellable within 48 hours of the event unless the event is cancelled or postponed by the organizer. Verified organizer refunds are processed back to the original payment method within 5-7 business days.");
        l.setCategoryAttributesJson("{\"dressCode\":\"Smart Festive / Party Wear\",\"ageLimit\":\"21+\",\"city\":\"Pune\"}");
        l.setPlatformFeePercent(new BigDecimal("3.00"));
        l.setTaxPercent(new BigDecimal("18.00"));
        l.setSeoTitle(title + " | 31 Dec 2026 Pune | FunWindo.com");
        l.setSeoDescription(shortDesc);
        l.setOgImageUrl(posterUrl);
        return listingRepository.save(l);
    }

    private void addTicket(Listing listing, String sku, String name, String group,
                           String price, int inventory, int min, int max, String inclusions) {
        TicketType tt = new TicketType();
        tt.setListing(listing);
        tt.setSku(sku);
        tt.setName(name);
        tt.setCategoryGroup(group);
        tt.setPrice(new BigDecimal(price));
        tt.setTotalInventory(inventory);
        tt.setRemainingInventory(inventory);
        tt.setReservedInventory(0);
        tt.setMinPerOrder(min);
        tt.setMaxPerOrder(max);
        tt.setInclusions(inclusions);
        tt.setActive(true);
        ticketTypeRepository.save(tt);
        listing.getTicketTypes().add(tt);
    }

    private void seedAdminUsers() {
        List<Object[]> users = List.of(
                new Object[]{"superadmin", "FunWindo@2027", "FunWindo Super Admin", "admin@funwindo.com", AdminRole.SUPER_ADMIN},
                new Object[]{"eventmgr", "Event@2027", "Pune Event Manager", "events@funwindo.com", AdminRole.EVENT_MANAGER},
                new Object[]{"finance", "Finance@2027", "Finance & Settlement Officer", "finance@funwindo.com", AdminRole.FINANCE},
                new Object[]{"support", "Support@2027", "Customer Support Lead", "support@funwindo.com", AdminRole.SUPPORT},
                new Object[]{"gatestaff", "Gate@2027", "Venue Gate Scanner Staff", "gate@funwindo.com", AdminRole.GATE_STAFF}
        );
        for (Object[] u : users) {
            AdminUser admin = new AdminUser();
            admin.setUsername((String) u[0]);
            admin.setPasswordHash(passwordEncoder.encode((String) u[1]));
            admin.setFullName((String) u[2]);
            admin.setEmail((String) u[3]);
            admin.setRole((AdminRole) u[4]);
            admin.setActive(true);
            adminUserRepository.save(admin);
        }
    }

    private void seedPolicies() {
        savePolicy("terms", "Terms & Conditions",
                "<p>Welcome to <strong>FunWindo.com</strong> (\"Luxury Is Finding You.\"). By booking passes through FunWindo, you agree to abide by the event organizer's entry rules, age restrictions, and venue safety guidelines.</p>" +
                "<ul><li>FunWindo acts as an authorized ticketing and discovery partner for verified event organizers.</li>" +
                "<li>Each digital ticket carries a unique cryptographically signed QR code valid for a single admission only.</li>" +
                "<li>Duplicate entry attempts are automatically flagged and rejected at the entry gate.</li>" +
                "<li>Prices, inclusions, and entry timing are published solely upon written confirmation from the organizer.</li></ul>");
        savePolicy("privacy", "Privacy Policy & Data Protection",
                "<p>FunWindo collects only the minimum customer information required for booking fulfilment, tax compliance, and event entry operations (full name, India mobile number, and email address).</p>" +
                "<ul><li><strong>Zero Payment Credential Storage:</strong> Card numbers, CVVs, and UPI PINs are never stored on FunWindo servers. All payments are processed via compliant payment gateway checkouts.</li>" +
                "<li><strong>QR Privacy:</strong> QR codes contain only an opaque cryptographically signed token and never expose personal customer data.</li>" +
                "<li><strong>Campaign Tracking:</strong> Marketing analytics track anonymized funnel events without exposing sensitive customer details.</li></ul>");
        savePolicy("refund", "Refund, Cancellation & Postponement Policy",
                "<p>Please review the cancellation and refund terms prior to completing your payment:</p>" +
                "<ul><li>All confirmed New Year event bookings are subject to the specific event's cancellation policy displayed on the event details page.</li>" +
                "<li>If an event is cancelled or postponed by the organizer, eligible refunds are initiated back to the original payment source and reflected in booking and ticket status.</li>" +
                "<li>Refund actions in the FunWindo system are strictly role-restricted and fully audited.</li></ul>");
    }

    private void savePolicy(String slug, String title, String html) {
        PolicyDocument p = new PolicyDocument();
        p.setSlug(slug);
        p.setTitle(title);
        p.setContentHtml(html);
        p.setUpdatedBy("system");
        policyDocumentRepository.save(p);
    }
}
