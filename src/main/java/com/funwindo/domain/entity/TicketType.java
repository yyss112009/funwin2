package com.funwindo.domain.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "ticket_types")
public class TicketType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "listing_id", nullable = false)
    private Listing listing;

    @Column(nullable = false, unique = true, length = 64)
    private String sku;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 40)
    private String categoryGroup; // Single, Couple, Group, VIP, Table Package

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private int totalInventory;

    @Column(nullable = false)
    private int remainingInventory;

    @Column(nullable = false)
    private int reservedInventory = 0;

    @Column(nullable = false)
    private int minPerOrder = 1;

    @Column(nullable = false)
    private int maxPerOrder = 10;

    @Column(length = 600)
    private String inclusions;

    @Column
    private Instant saleWindowStart;

    @Column
    private Instant saleWindowEnd;

    @Column(nullable = false)
    private boolean active = true;

    public int getAvailableToBook() {
        return Math.max(0, remainingInventory - reservedInventory);
    }

    public int getMaxBookablePerOrder() {
        return Math.min(maxPerOrder, getAvailableToBook());
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Listing getListing() { return listing; }
    public void setListing(Listing listing) { this.listing = listing; }
    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCategoryGroup() { return categoryGroup; }
    public void setCategoryGroup(String categoryGroup) { this.categoryGroup = categoryGroup; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public int getTotalInventory() { return totalInventory; }
    public void setTotalInventory(int totalInventory) { this.totalInventory = totalInventory; }
    public int getRemainingInventory() { return remainingInventory; }
    public void setRemainingInventory(int remainingInventory) { this.remainingInventory = remainingInventory; }
    public int getReservedInventory() { return reservedInventory; }
    public void setReservedInventory(int reservedInventory) { this.reservedInventory = reservedInventory; }
    public int getMinPerOrder() { return minPerOrder; }
    public void setMinPerOrder(int minPerOrder) { this.minPerOrder = minPerOrder; }
    public int getMaxPerOrder() { return maxPerOrder; }
    public void setMaxPerOrder(int maxPerOrder) { this.maxPerOrder = maxPerOrder; }
    public String getInclusions() { return inclusions; }
    public void setInclusions(String inclusions) { this.inclusions = inclusions; }
    public Instant getSaleWindowStart() { return saleWindowStart; }
    public void setSaleWindowStart(Instant saleWindowStart) { this.saleWindowStart = saleWindowStart; }
    public Instant getSaleWindowEnd() { return saleWindowEnd; }
    public void setSaleWindowEnd(Instant saleWindowEnd) { this.saleWindowEnd = saleWindowEnd; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
