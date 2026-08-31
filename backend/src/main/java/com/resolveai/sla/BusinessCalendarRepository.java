package com.resolveai.sla;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BusinessCalendarRepository extends JpaRepository<BusinessCalendar, UUID> {

    List<BusinessCalendar> findByActiveTrueOrderByNameAsc();
}
