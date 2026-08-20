package com.renatoboranga.nexbank.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_events")
public class AuditEvent {

    @Id
    private UUID id;

    @Column(nullable = false, length = 60)
    private String action;

    @Column(nullable = false, length = 64)
    private String actor;

    @Column(name = "entity_type", nullable = false, length = 40)
    private String entityType;

    @Column(name = "entity_id", nullable = false, length = 64)
    private String entityId;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected AuditEvent() {
    }

    public AuditEvent(String action, String actor, String entityType, String entityId) {
        this.id = UUID.randomUUID();
        this.action = action;
        this.actor = actor;
        this.entityType = entityType;
        this.entityId = entityId;
        this.occurredAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getAction() { return action; }
    public String getActor() { return actor; }
    public String getEntityType() { return entityType; }
    public String getEntityId() { return entityId; }
    public Instant getOccurredAt() { return occurredAt; }
}
