package com.funwindo.domain.enums;

public enum BookingType {
    FIXED_TICKET("Fixed Ticket (Events)"),
    DATE_BASED_STAY("Date-Based Stay (Future Phase)"),
    TIME_SLOT_ACTIVITY("Time-Slot Activity (Future Phase)"),
    PACKAGE_VOUCHER("Package / Voucher (Future Phase)"),
    ENQUIRY("Enquiry / Manual Confirmation (Future Phase)");

    private final String label;

    BookingType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
