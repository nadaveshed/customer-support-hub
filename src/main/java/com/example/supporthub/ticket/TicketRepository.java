package com.example.supporthub.ticket;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface TicketRepository extends MongoRepository<Ticket, String> {

    Optional<Ticket> findByIdempotencyKey(String idempotencyKey);

    boolean existsByIdempotencyKey(String idempotencyKey);

    Page<Ticket> findByCustomerExternalId(String customerExternalId, Pageable pageable);

    Page<Ticket> findByStatus(TicketStatus status, Pageable pageable);

    Page<Ticket> findByPriority(TicketPriority priority, Pageable pageable);

    Page<Ticket> findByStatusAndPriority(TicketStatus status, TicketPriority priority, Pageable pageable);

    Page<Ticket> findByCustomerExternalIdAndStatus(String customerExternalId, TicketStatus status, Pageable pageable);

    Page<Ticket> findByCreatedAtAfter(LocalDateTime date, Pageable pageable);

    @Query("{ 'customerExternalId': ?0, $and: [ { $or: [ { 'status': ?1 }, { ?1: null } ] }, { $or: [ { 'priority': ?2 }, { ?2: null } ] } ] }")
    Page<Ticket> findByCustomerExternalIdWithFilters(
            String customerExternalId,
            TicketStatus status,
            TicketPriority priority,
            Pageable pageable);

    Page<Ticket> findByAssignedAgentExternalId(String agentExternalId, Pageable pageable);
}
