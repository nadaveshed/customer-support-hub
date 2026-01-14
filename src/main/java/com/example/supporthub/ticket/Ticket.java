package com.example.supporthub.ticket;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Document(collection = "tickets")
@CompoundIndexes({
        @CompoundIndex(name = "customer_status_idx", def = "{'customerExternalId': 1, 'status': 1}"),
        @CompoundIndex(name = "status_priority_idx", def = "{'status': 1, 'priority': 1}"),
        @CompoundIndex(name = "created_at_idx", def = "{'createdAt': -1}")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Ticket {

    @Id
    private String id;

    @Indexed(unique = true)
    private String idempotencyKey;

    private Long customerId;

    @Indexed
    private String customerExternalId;

    private String customerName;

    private String subject;
    private String description;

    @Indexed
    private TicketStatus status;

    @Indexed
    private TicketPriority priority;

    private String assignedAgentExternalId;
    private String assignedAgentName;

    @Builder.Default
    private List<TicketEvent> events = new ArrayList<>();

    @Builder.Default
    private List<TicketComment> comments = new ArrayList<>();

    @CreatedDate
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;

    public void addEvent(TicketEvent event) {
        if (this.events == null) {
            this.events = new ArrayList<>();
        }
        this.events.add(event);
    }

    public void addComment(TicketComment comment) {
        if (this.comments == null) {
            this.comments = new ArrayList<>();
        }
        this.comments.add(comment);
    }

    public boolean isClosed() {
        return status == TicketStatus.CLOSED || status == TicketStatus.RESOLVED;
    }
}
