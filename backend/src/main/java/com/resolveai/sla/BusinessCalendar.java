package com.resolveai.sla;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * A working-hours definition an {@link SlaPolicy} can point at. Stored as minutes-from-midnight
 * plus an ISO day list so the window survives timezone changes without a schema migration.
 */
@Entity
@Table(name = "business_calendars")
public class BusinessCalendar {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(nullable = false)
    private String timezone = "UTC";

    @Column(name = "work_start_minute", nullable = false)
    private int workStartMinute = 540;

    @Column(name = "work_end_minute", nullable = false)
    private int workEndMinute = 1020;

    /** ISO-8601 day numbers, comma separated: {@code 1,2,3,4,5} is Monday through Friday. */
    @Column(name = "work_days", nullable = false)
    private String workDays = "1,2,3,4,5";

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "business_calendar_holidays", joinColumns = @JoinColumn(name = "calendar_id"))
    @Column(name = "holiday_date", nullable = false)
    private Set<LocalDate> holidays = new HashSet<>();

    /** Builds the calculator this calendar describes. */
    public BusinessHoursCalculator toCalculator() {
        return new BusinessHoursCalculator(
                ZoneId.of(timezone),
                LocalTime.ofSecondOfDay(workStartMinute * 60L),
                LocalTime.ofSecondOfDay(workEndMinute * 60L),
                parseWorkDays(),
                holidays
        );
    }

    public Set<DayOfWeek> parseWorkDays() {
        return Arrays.stream(workDays.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> DayOfWeek.of(Integer.parseInt(s)))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public int getWorkStartMinute() { return workStartMinute; }
    public void setWorkStartMinute(int workStartMinute) { this.workStartMinute = workStartMinute; }
    public int getWorkEndMinute() { return workEndMinute; }
    public void setWorkEndMinute(int workEndMinute) { this.workEndMinute = workEndMinute; }
    public String getWorkDays() { return workDays; }
    public void setWorkDays(String workDays) { this.workDays = workDays; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getCreatedAt() { return createdAt; }
    public Set<LocalDate> getHolidays() { return holidays; }
    public void setHolidays(Set<LocalDate> holidays) { this.holidays = holidays; }
}
