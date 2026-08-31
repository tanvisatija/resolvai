package com.resolveai.sla;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sla_policies")
public class SlaPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    private String priority;
    @Column(name = "customer_tier")
    private String customerTier;
    private String category;

    @Column(name = "first_response_minutes", nullable = false)
    private int firstResponseMinutes;

    @Column(name = "resolution_minutes", nullable = false)
    private int resolutionMinutes;

    @Column(name = "warning_threshold_percent", nullable = false)
    private int warningThresholdPercent = 80;

    @Column(name = "escalation_minutes", nullable = false)
    private int escalationMinutes;

    @Column(name = "business_hours_only", nullable = false)
    private boolean businessHoursOnly = false;

    /** Working-hours definition used when {@link #businessHoursOnly} is set. */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "business_calendar_id")
    private BusinessCalendar businessCalendar;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getCustomerTier() { return customerTier; }
    public void setCustomerTier(String customerTier) { this.customerTier = customerTier; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public int getFirstResponseMinutes() { return firstResponseMinutes; }
    public void setFirstResponseMinutes(int firstResponseMinutes) { this.firstResponseMinutes = firstResponseMinutes; }
    public int getResolutionMinutes() { return resolutionMinutes; }
    public void setResolutionMinutes(int resolutionMinutes) { this.resolutionMinutes = resolutionMinutes; }
    public int getWarningThresholdPercent() { return warningThresholdPercent; }
    public void setWarningThresholdPercent(int warningThresholdPercent) { this.warningThresholdPercent = warningThresholdPercent; }
    public int getEscalationMinutes() { return escalationMinutes; }
    public void setEscalationMinutes(int escalationMinutes) { this.escalationMinutes = escalationMinutes; }
    public boolean isBusinessHoursOnly() { return businessHoursOnly; }
    public void setBusinessHoursOnly(boolean businessHoursOnly) { this.businessHoursOnly = businessHoursOnly; }
    public BusinessCalendar getBusinessCalendar() { return businessCalendar; }
    public void setBusinessCalendar(BusinessCalendar businessCalendar) { this.businessCalendar = businessCalendar; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getCreatedAt() { return createdAt; }
}
