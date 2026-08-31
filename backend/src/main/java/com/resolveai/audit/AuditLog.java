package com.resolveai.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "audit_logs")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "actor_id")
    private UUID actorId;

    @Column(nullable = false)
    private String action;

    @Column(name = "entity_type", nullable = false)
    private String entityType;

    @Column(name = "entity_id", nullable = false)
    private UUID entityId;

    @Column(name = "correlation_id")
    private String correlationId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "before_value")
    private Map<String, Object> beforeValue;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "after_value")
    private Map<String, Object> afterValue;

    @Column(nullable = false)
    private String summary;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() {
        return id;
    }

    public UUID getActorId() {
        return actorId;
    }

    public String getAction() {
        return action;
    }

    public String getEntityType() {
        return entityType;
    }

    public UUID getEntityId() {
        return entityId;
    }

    public String getSummary() {
        return summary;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    void setActorId(UUID actorId) {
        this.actorId = actorId;
    }

    void setAction(String action) {
        this.action = action;
    }

    void setEntityType(String entityType) {
        this.entityType = entityType;
    }

    void setEntityId(UUID entityId) {
        this.entityId = entityId;
    }

    void setCorrelationId(String correlationId) {
        this.correlationId = correlationId;
    }

    void setBeforeValue(Map<String, Object> beforeValue) {
        this.beforeValue = beforeValue;
    }

    void setAfterValue(Map<String, Object> afterValue) {
        this.afterValue = afterValue;
    }

    void setSummary(String summary) {
        this.summary = summary;
    }
}
