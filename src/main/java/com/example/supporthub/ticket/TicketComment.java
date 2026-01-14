package com.example.supporthub.ticket;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Ticket Comment - Embedded Document
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TicketComment {

    private String id;                  // UUID for the comment
    private String content;             // Comment text
    private String authorExternalId;    // Who wrote the comment (external ID)
    private String authorName;          // Display name
    private String authorRole;          // CUSTOMER, AGENT, ADMIN
    private boolean internal;           // If true, only visible to AGENT/ADMIN
    private LocalDateTime createdAt;
}
