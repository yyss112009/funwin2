package com.funwindo.repository;

import com.funwindo.domain.entity.AnalyticsEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AnalyticsEventRepository extends JpaRepository<AnalyticsEvent, Long> {
    @Query("SELECT a.eventName, COUNT(a) FROM AnalyticsEvent a GROUP BY a.eventName")
    List<Object[]> countGroupedByEventName();
}
