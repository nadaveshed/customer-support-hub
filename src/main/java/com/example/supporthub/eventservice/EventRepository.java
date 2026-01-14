package com.example.supporthub.eventservice;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import java.util.List;

/**
 * Event Repository (MySQL/JPA)
 */
@Repository
public interface EventRepository extends JpaRepository<Event, Long> {

    /**
     * Find pending events for processing.
     * Uses pessimistic write lock to prevent concurrent processing.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Event e WHERE e.status = 'PENDING' ORDER BY e.createdAt ASC")
    List<Event> findPendingEventsForProcessing(@Param("limit") int limit);

    /**
     * Find events by status.
     */
    List<Event> findByStatus(EventStatus status);

    /**
     * Check if an event exists for a specific aggregate.
     */
    boolean existsByAggregateTypeAndAggregateId(String aggregateType, String aggregateId);

    /**
     * Count pending events (for monitoring).
     */
    long countByStatus(EventStatus status);
}
