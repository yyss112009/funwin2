package com.funwindo.service;

import com.funwindo.domain.entity.AnalyticsEvent;
import com.funwindo.repository.AnalyticsEventRepository;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AnalyticsService {

    private final AnalyticsEventRepository repository;

    public AnalyticsService(AnalyticsEventRepository repository) {
        this.repository = repository;
    }

    public void track(String eventName, Long listingId, String ticketType, String campaignSource, String orderReference) {
        if (eventName == null || eventName.isBlank()) return;
        AnalyticsEvent ev = new AnalyticsEvent();
        ev.setEventName(eventName.trim());
        ev.setListingId(listingId);
        ev.setTicketType(ticketType);
        ev.setCampaignSource(campaignSource);
        ev.setOrderReference(orderReference);
        repository.save(ev);
    }

    public Map<String, Long> getFunnelSummary() {
        List<String> expectedEvents = List.of(
                "page_view", "event_list_view", "event_view", "ticket_select",
                "checkout_start", "customer_details_submit", "payment_initiated",
                "payment_success", "payment_failed", "booking_confirmed",
                "ticket_download", "whatsapp_click", "share_click"
        );
        Map<String, Long> map = new LinkedHashMap<>();
        for (String name : expectedEvents) {
            map.put(name, 0L);
        }
        for (Object[] row : repository.countGroupedByEventName()) {
            map.put((String) row[0], (Long) row[1]);
        }
        return map;
    }
}
