package com.example.supporthub.eventservice;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Event Entity (MySQL/JPA)
 * 
 * Stores events that need to be processed asynchronously.
 * This is the core of the Transactional Outbox pattern.
 * 
 * Flow:
 * 1. Business operation creates Event in same MySQL transaction
 * 2. EventProcessor polls for PENDING events
 * 3. Processor executes MongoDB operations
 * 4. Event marked as COMPLETED or FAILED
 * 
 * Guarantees:
 * - Atomicity: Event is created in same transaction as business operation
 * - At-least-once delivery: Events are retried on failure
 * - Idempotency: aggregateId (idempotency key) prevents duplicates
 */
@Entity
@Table(name = "outbox_events", indexes = {
        @Index(name = "idx_outbox_status", columnList = "status"),
        @Index(name = "idx_outbox_aggregate", columnList = "aggregateType, aggregateId")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Type of aggregate (e.g., "TICKET")
     */
    @Column(nullable = false, length = 50)
    private String aggregateType;

    /**
     * Unique ID for the aggregate - serves as idempotency key.
     * For tickets, this is the UUID generated before insertion.
     */
    @Column(nullable = false, length = 255)
    private String aggregateId;

    /**
     * Type of event (e.g., TICKET_CREATED)
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private EventType eventType;

    /**
     * JSON payload containing all data needed to process the event.
     */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    /**
     * Current processing status.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private EventStatus status = EventStatus.PENDING;

    /**
     * Number of processing attempts.
     */
    @Column(nullable = false)
    @Builder.Default
    private Integer retryCount = 0;

    /**
     * Error message from last failed attempt.
     */
    @Column(columnDefinition = "TEXT")
    private String lastError;

    /**
     * When the event was created.
     */
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /**
     * When the event was last processed (or attempted).
     */
    private LocalDateTime processedAt;

    /**
     * Increment retry count and update error.
     */
    public void recordFailure(String error) {
        this.retryCount++;
        this.lastError = error;
        this.processedAt = LocalDateTime.now();
    }

    /**
     * Mark as successfully processed.
     */
    public void markCompleted() {
        this.status = EventStatus.COMPLETED;
        this.processedAt = LocalDateTime.now();
    }

    /**
     * Mark as permanently failed.
     */
    public void markFailed(String error) {
        this.status = EventStatus.FAILED;
        this.lastError = error;
        this.processedAt = LocalDateTime.now();
    }
}
