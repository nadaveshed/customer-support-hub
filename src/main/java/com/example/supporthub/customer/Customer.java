package com.example.supporthub.customer;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Customer Entity (MySQL/JPA)
 * 
 * Represents a customer in the support system.
 * externalId maps to the JWT subject (sub) claim.
 * openTicketCount is updated atomically when tickets are created/closed.
 */
@Entity
@Table(name = "customers", indexes = {
    @Index(name = "idx_customer_external_id", columnList = "externalId", unique = true),
    @Index(name = "idx_customer_email", columnList = "email", unique = true)
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * External ID from OAuth2 provider (JWT subject).
     * This is the primary identifier used for authentication mapping.
     */
    @Column(nullable = false, unique = true, length = 255)
    private String externalId;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(nullable = false, length = 100)
    private String firstName;

    @Column(nullable = false, length = 100)
    private String lastName;

    @Column(length = 20)
    private String phone;

    @Column(length = 255)
    private String company;

    /**
     * Counter for open tickets. Updated atomically via repository method
     * during ticket creation (increment) and closure (decrement).
     */
    @Column(nullable = false)
    @Builder.Default
    private Integer openTicketCount = 0;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    /**
     * Returns full name for display purposes.
     */
    public String getFullName() {
        return firstName + " " + lastName;
    }
}
