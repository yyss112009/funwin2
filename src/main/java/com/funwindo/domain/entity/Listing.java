package com.funwindo.domain.entity;

import com.funwindo.domain.enums.BookingType;
import com.funwindo.domain.enums.ListingStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "listings")
public class Listing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 160)
    private String slug;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(nullable = false, length = 360)
    private String shortDescription;

    @Column(nullable = false, length = 2500)
    private String fullDescription;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "subcategory_id")
    private Subcategory subcategory;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private BookingType bookingType = BookingType.FIXED_TICKET;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "organizer_id", nullable = false)
    private Organizer organizer;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "location_id", nullable = false)
    private Location location;

    @Column(nullable = false, length = 160)
    private String venueName;

    @Column(nullable = false, length = 360)
    private String fullAddress;

    @Column(length = 500)
    private String mapUrl;

    @Column(length = 500)
    private String parkingAndAccessInfo;

    @Column(length = 500)
    private String entryGateInstructions;

    @Column
    private LocalDate eventDate;

    @Column
    private LocalTime startTime;

    @Column
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ListingStatus status = ListingStatus.BOOKING_OPEN;

    @Column(nullable = false)
    private boolean featured = false;

    @Column(nullable = false, length = 500)
    private String posterUrl;

    @Column(length = 1200)
    private String highlightsText;

    @Column(length = 1200)
    private String rulesText;

    @Column(length = 1200)
    private String cancellationPolicyText;

    @Column(length = 1500)
    private String categoryAttributesJson;

    @Column(precision = 5, scale = 2)
    private BigDecimal platformFeePercent;

    @Column(precision = 5, scale = 2)
    private BigDecimal taxPercent;

    @Column(length = 180)
    private String seoTitle;

    @Column(length = 340)
    private String seoDescription;

    @Column(length = 500)
    private String ogImageUrl;

    @OneToMany(mappedBy = "listing", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @OrderBy("price ASC")
    private List<TicketType> ticketTypes = new ArrayList<>();

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    public BigDecimal getStartingPrice() {
        return ticketTypes.stream()
                .filter(TicketType::isActive)
                .map(TicketType::getPrice)
                .min(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
    }

    public int getTotalRemainingInventory() {
        return ticketTypes.stream()
                .filter(TicketType::isActive)
                .mapToInt(TicketType::getAvailableToBook)
                .sum();
    }

    public List<String> getHighlightsList() {
        if (highlightsText == null || highlightsText.isBlank()) return List.of();
        return List.of(highlightsText.split("\\|"));
    }

    public List<String> getRulesList() {
        if (rulesText == null || rulesText.isBlank()) return List.of();
        return List.of(rulesText.split("\\|"));
    }

    // Getters and setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getShortDescription() { return shortDescription; }
    public void setShortDescription(String shortDescription) { this.shortDescription = shortDescription; }
    public String getFullDescription() { return fullDescription; }
    public void setFullDescription(String fullDescription) { this.fullDescription = fullDescription; }
    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }
    public Subcategory getSubcategory() { return subcategory; }
    public void setSubcategory(Subcategory subcategory) { this.subcategory = subcategory; }
    public BookingType getBookingType() { return bookingType; }
    public void setBookingType(BookingType bookingType) { this.bookingType = bookingType; }
    public Organizer getOrganizer() { return organizer; }
    public void setOrganizer(Organizer organizer) { this.organizer = organizer; }
    public Location getLocation() { return location; }
    public void setLocation(Location location) { this.location = location; }
    public String getVenueName() { return venueName; }
    public void setVenueName(String venueName) { this.venueName = venueName; }
    public String getFullAddress() { return fullAddress; }
    public void setFullAddress(String fullAddress) { this.fullAddress = fullAddress; }
    public String getMapUrl() { return mapUrl; }
    public void setMapUrl(String mapUrl) { this.mapUrl = mapUrl; }
    public String getParkingAndAccessInfo() { return parkingAndAccessInfo; }
    public void setParkingAndAccessInfo(String parkingAndAccessInfo) { this.parkingAndAccessInfo = parkingAndAccessInfo; }
    public String getEntryGateInstructions() { return entryGateInstructions; }
    public void setEntryGateInstructions(String entryGateInstructions) { this.entryGateInstructions = entryGateInstructions; }
    public LocalDate getEventDate() { return eventDate; }
    public void setEventDate(LocalDate eventDate) { this.eventDate = eventDate; }
    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }
    public ListingStatus getStatus() { return status; }
    public void setStatus(ListingStatus status) { this.status = status; }
    public boolean isFeatured() { return featured; }
    public void setFeatured(boolean featured) { this.featured = featured; }
    public String getPosterUrl() { return posterUrl; }
    public void setPosterUrl(String posterUrl) { this.posterUrl = posterUrl; }
    public String getHighlightsText() { return highlightsText; }
    public void setHighlightsText(String highlightsText) { this.highlightsText = highlightsText; }
    public String getRulesText() { return rulesText; }
    public void setRulesText(String rulesText) { this.rulesText = rulesText; }
    public String getCancellationPolicyText() { return cancellationPolicyText; }
    public void setCancellationPolicyText(String cancellationPolicyText) { this.cancellationPolicyText = cancellationPolicyText; }
    public String getCategoryAttributesJson() { return categoryAttributesJson; }
    public void setCategoryAttributesJson(String categoryAttributesJson) { this.categoryAttributesJson = categoryAttributesJson; }
    public BigDecimal getPlatformFeePercent() { return platformFeePercent; }
    public void setPlatformFeePercent(BigDecimal platformFeePercent) { this.platformFeePercent = platformFeePercent; }
    public BigDecimal getTaxPercent() { return taxPercent; }
    public void setTaxPercent(BigDecimal taxPercent) { this.taxPercent = taxPercent; }
    public String getSeoTitle() { return seoTitle; }
    public void setSeoTitle(String seoTitle) { this.seoTitle = seoTitle; }
    public String getSeoDescription() { return seoDescription; }
    public void setSeoDescription(String seoDescription) { this.seoDescription = seoDescription; }
    public String getOgImageUrl() { return ogImageUrl; }
    public void setOgImageUrl(String ogImageUrl) { this.ogImageUrl = ogImageUrl; }
    public List<TicketType> getTicketTypes() { return ticketTypes; }
    public void setTicketTypes(List<TicketType> ticketTypes) { this.ticketTypes = ticketTypes; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
