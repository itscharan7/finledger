package com.finledger.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "audit_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "actor_id")
    private Long actorId; // nullable - system-triggered actions have no actor

    @Column(nullable = false)
    private String action; // e.g. "TRANSFER_CREATED", "ACCOUNT_FROZEN"

    @Column(name = "entity_type", nullable = false)
    private String entityType; // e.g. "Transaction", "Account"

    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    @Column(columnDefinition = "TEXT")
    private String metadata; // JSON-serialized details

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }
}
