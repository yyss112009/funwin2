package com.funwindo.domain.enums;

public enum ListingStatus {
    DRAFT("Draft"),
    BOOKING_OPEN("Booking Open"),
    SOLD_OUT("Sold Out"),
    COMING_SOON("Coming Soon"),
    BOOKING_CLOSED("Booking Closed"),
    UNPUBLISHED("Unpublished");

    private final String displayLabel;

    ListingStatus(String displayLabel) {
        this.displayLabel = displayLabel;
    }

    public String getDisplayLabel() {
        return displayLabel;
    }
}
