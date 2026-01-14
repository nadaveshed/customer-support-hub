package com.example.supporthub.ticket;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Ticket Event - Embedded Document for event history
 * 
 * Records all changes and actions on a ticket for audit trail.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TicketEvent {

    private String eventType;           // CREATED, STATUS_CHANGED, PRIORITY_CHANGED, COMMENT_ADDED, ASSIGNED
    private String description;         // Human-readable description
    private String performedBy;         // External ID of the user who performed the action
    private String performedByRole;     // CUSTOMER, AGENT, ADMIN
    private String previousValue;       // For changes - the old value
    private String newValue;            // For changes - the new value
    private LocalDateTime timestamp;

    /**
     * Create a status change event.
     */
    public static TicketEvent statusChanged(String performedBy, String role, TicketStatus from, TicketStatus to) {
        return TicketEvent.builder()
                .eventType("STATUS_CHANGED")
                .description("Status changed from " + from + " to " + to)
                .performedBy(performedBy)
                .performedByRole(role)
                .previousValue(from != null ? from.name() : null)
                .newValue(to.name())
                .timestamp(LocalDateTime.now())
                .build();
    }

    /**
     * Create a ticket created event.
     */
    public static TicketEvent created(String performedBy, String role) {
        return TicketEvent.builder()
                .eventType("CREATED")
                .description("Ticket created")
                .performedBy(performedBy)
                .performedByRole(role)
                .timestamp(LocalDateTime.now())
                .build();
    }

    /**
     * Create a comment added event.
     */
    public static TicketEvent commentAdded(String performedBy, String role, String commentPreview) {
        return TicketEvent.builder()
                .eventType("COMMENT_ADDED")
                .description("Comment added: " + commentPreview)
                .performedBy(performedBy)
                .performedByRole(role)
                .timestamp(LocalDateTime.now())
                .build();
    }
}
