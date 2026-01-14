package com.example.supporthub.customer;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Customer Repository (MySQL/JPA)
 * 
 * Provides atomic operations for openTicketCount to support
 * cross-database consistency with MongoDB tickets.
 */
@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    /**
     * Find customer by external ID (JWT subject).
     */
    Optional<Customer> findByExternalId(String externalId);

    /**
     * Find customer by email address.
     */
    Optional<Customer> findByEmail(String email);

    /**
     * Check if a customer exists by external ID.
     */
    boolean existsByExternalId(String externalId);

    /**
     * Check if email is already registered.
     */
    boolean existsByEmail(String email);

    /**
     * Search customers by name or email (for AGENT/ADMIN).
     */
    @Query("SELECT c FROM Customer c WHERE " +
           "LOWER(c.firstName) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(c.lastName) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(c.email) LIKE LOWER(CONCAT('%', :query, '%'))")
    Page<Customer> searchByNameOrEmail(@Param("query") String query, Pageable pageable);

    /**
     * Atomically increment openTicketCount.
     * Used when a new ticket is created for this customer.
     * 
     * @return number of rows updated (should be 1)
     */
    @Modifying
    @Query("UPDATE Customer c SET c.openTicketCount = c.openTicketCount + 1 WHERE c.id = :customerId")
    int incrementOpenTicketCount(@Param("customerId") Long customerId);

    /**
     * Atomically decrement openTicketCount.
     * Used when a ticket is closed or resolved.
     * 
     * @return number of rows updated (should be 1)
     */
    @Modifying
    @Query("UPDATE Customer c SET c.openTicketCount = c.openTicketCount - 1 WHERE c.id = :customerId AND c.openTicketCount > 0")
    int decrementOpenTicketCount(@Param("customerId") Long customerId);
}
