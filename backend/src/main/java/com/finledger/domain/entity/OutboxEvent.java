package com.finledger.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Transactional Outbox pattern. When a transaction completes, an OutboxEvent
 * row is written IN THE SAME DATABASE TRANSACTION as the ledger entries.
 * A separate poller (OutboxEventPublisher) picks up unpublished rows and
 * pushes them to Kafka, then marks them published. This guarantees the
 * event is never lost even if the app crashes between committing to
 * Postgres and calling Kafka - something a naive "commit, then call
 * kafkaTemplate.send()" approach cannot guarantee.
 */
@Entity
@Table(name = "outbox_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "aggregate_type", nullable = false)
    private String aggregateType; // e.g. "Transaction"

    @Column(name = "aggregate_id", nullable = false)
    private Long aggregateId;

    @Column(name = "event_type", nullable = false)
    private String eventType; // e.g. "transaction.completed"

    @Column(columnDefinition = "TEXT", nullable = false)
    private String payload; // JSON-serialized event body

    @Column(nullable = false)
    private boolean published;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
        this.published = false;
    }
}
