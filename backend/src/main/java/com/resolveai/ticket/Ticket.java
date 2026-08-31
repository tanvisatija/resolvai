package com.resolveai.ticket;

import com.resolveai.sla.SlaPolicy;
import com.resolveai.team.Team;
import com.resolveai.user.Organization;
import com.resolveai.user.User;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import com.resolveai.team.Skill;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "tickets")
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "ticket_key", nullable = false, unique = true)
    private String ticketKey;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private User customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id")
    private Organization organization;

    private String category;
    private String subcategory;
    private String product;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TicketPriority priority;

    private String severity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TicketStatus status;

    @Column(nullable = false)
    private String channel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_engineer_id")
    private User assignedEngineer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_team_id")
    private Team assignedTeam;

    private String impact;

    @Column(name = "affected_users_count")
    private Integer affectedUsersCount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sla_policy_id")
    private SlaPolicy slaPolicy;

    @Column(name = "first_response_deadline")
    private Instant firstResponseDeadline;

    @Column(name = "resolution_deadline")
    private Instant resolutionDeadline;

    @Column(name = "first_response_at")
    private Instant firstResponseAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "reopen_count", nullable = false)
    private int reopenCount = 0;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "duplicate_of_id")
    private Ticket duplicateOf;

    @Column(name = "classification_explanation", columnDefinition = "TEXT")
    private String classificationExplanation;

    @Column(name = "classification_confidence")
    private BigDecimal classificationConfidence;

    @Column(name = "classification_provider")
    private String classificationProvider;

    @Column(name = "assignment_explanation", columnDefinition = "TEXT")
    private String assignmentExplanation;

    @Column(name = "satisfaction_rating")
    private Integer satisfactionRating;

    @Column(name = "satisfaction_comment", columnDefinition = "TEXT")
    private String satisfactionComment;

    @Column(name = "sla_first_response_status", nullable = false)
    private String slaFirstResponseStatus = "ON_TRACK";

    @Column(name = "sla_resolution_status", nullable = false)
    private String slaResolutionStatus = "ON_TRACK";

    /** Set while the SLA clock is stopped (customer-pending); null when the clock is running. */
    @Column(name = "sla_paused_at")
    private Instant slaPausedAt;

    /** Total time the SLA clock has been stopped across all pauses. */
    @Column(name = "sla_paused_millis", nullable = false)
    private long slaPausedMillis = 0L;

    @Column(name = "escalated_at")
    private Instant escalatedAt;

    @Column(name = "escalation_level", nullable = false)
    private int escalationLevel = 0;

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @ElementCollection
    @CollectionTable(name = "ticket_tags", joinColumns = @JoinColumn(name = "ticket_id"))
    @Column(name = "tag")
    private Set<String> tags = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "ticket_required_skills",
            joinColumns = @JoinColumn(name = "ticket_id"),
            inverseJoinColumns = @JoinColumn(name = "skill_id"))
    private Set<Skill> requiredSkills = new HashSet<>();

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getTicketKey() { return ticketKey; }
    public void setTicketKey(String ticketKey) { this.ticketKey = ticketKey; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public User getCustomer() { return customer; }
    public void setCustomer(User customer) { this.customer = customer; }
    public Organization getOrganization() { return organization; }
    public void setOrganization(Organization organization) { this.organization = organization; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getSubcategory() { return subcategory; }
    public void setSubcategory(String subcategory) { this.subcategory = subcategory; }
    public String getProduct() { return product; }
    public void setProduct(String product) { this.product = product; }
    public TicketPriority getPriority() { return priority; }
    public void setPriority(TicketPriority priority) { this.priority = priority; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public TicketStatus getStatus() { return status; }
    public void setStatus(TicketStatus status) { this.status = status; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public User getAssignedEngineer() { return assignedEngineer; }
    public void setAssignedEngineer(User assignedEngineer) { this.assignedEngineer = assignedEngineer; }
    public Team getAssignedTeam() { return assignedTeam; }
    public void setAssignedTeam(Team assignedTeam) { this.assignedTeam = assignedTeam; }
    public String getImpact() { return impact; }
    public void setImpact(String impact) { this.impact = impact; }
    public Integer getAffectedUsersCount() { return affectedUsersCount; }
    public void setAffectedUsersCount(Integer affectedUsersCount) { this.affectedUsersCount = affectedUsersCount; }
    public SlaPolicy getSlaPolicy() { return slaPolicy; }
    public void setSlaPolicy(SlaPolicy slaPolicy) { this.slaPolicy = slaPolicy; }
    public Instant getFirstResponseDeadline() { return firstResponseDeadline; }
    public void setFirstResponseDeadline(Instant firstResponseDeadline) { this.firstResponseDeadline = firstResponseDeadline; }
    public Instant getResolutionDeadline() { return resolutionDeadline; }
    public void setResolutionDeadline(Instant resolutionDeadline) { this.resolutionDeadline = resolutionDeadline; }
    public Instant getFirstResponseAt() { return firstResponseAt; }
    public void setFirstResponseAt(Instant firstResponseAt) { this.firstResponseAt = firstResponseAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
    public Instant getClosedAt() { return closedAt; }
    public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
    public int getReopenCount() { return reopenCount; }
    public void setReopenCount(int reopenCount) { this.reopenCount = reopenCount; }
    public Ticket getDuplicateOf() { return duplicateOf; }
    public void setDuplicateOf(Ticket duplicateOf) { this.duplicateOf = duplicateOf; }
    public String getClassificationExplanation() { return classificationExplanation; }
    public void setClassificationExplanation(String classificationExplanation) { this.classificationExplanation = classificationExplanation; }
    public BigDecimal getClassificationConfidence() { return classificationConfidence; }
    public void setClassificationConfidence(BigDecimal classificationConfidence) { this.classificationConfidence = classificationConfidence; }
    public String getClassificationProvider() { return classificationProvider; }
    public void setClassificationProvider(String classificationProvider) { this.classificationProvider = classificationProvider; }
    public String getAssignmentExplanation() { return assignmentExplanation; }
    public void setAssignmentExplanation(String assignmentExplanation) { this.assignmentExplanation = assignmentExplanation; }
    public Integer getSatisfactionRating() { return satisfactionRating; }
    public void setSatisfactionRating(Integer satisfactionRating) { this.satisfactionRating = satisfactionRating; }
    public String getSatisfactionComment() { return satisfactionComment; }
    public void setSatisfactionComment(String satisfactionComment) { this.satisfactionComment = satisfactionComment; }
    public String getSlaFirstResponseStatus() { return slaFirstResponseStatus; }
    public void setSlaFirstResponseStatus(String slaFirstResponseStatus) { this.slaFirstResponseStatus = slaFirstResponseStatus; }
    public String getSlaResolutionStatus() { return slaResolutionStatus; }
    public void setSlaResolutionStatus(String slaResolutionStatus) { this.slaResolutionStatus = slaResolutionStatus; }
    public Instant getSlaPausedAt() { return slaPausedAt; }
    public void setSlaPausedAt(Instant slaPausedAt) { this.slaPausedAt = slaPausedAt; }
    public long getSlaPausedMillis() { return slaPausedMillis; }
    public void setSlaPausedMillis(long slaPausedMillis) { this.slaPausedMillis = slaPausedMillis; }
    public Instant getEscalatedAt() { return escalatedAt; }
    public void setEscalatedAt(Instant escalatedAt) { this.escalatedAt = escalatedAt; }
    public int getEscalationLevel() { return escalationLevel; }
    public void setEscalationLevel(int escalationLevel) { this.escalationLevel = escalationLevel; }
    public Long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Set<String> getTags() { return tags; }
    public Set<Skill> getRequiredSkills() { return requiredSkills; }
}
