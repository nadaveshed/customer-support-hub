package com.example.supporthub.ticket.dto;

import com.example.supporthub.ticket.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * DTO for ticket response.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TicketResponse {

    private String id;
    private Long customerId;
    private String customerExternalId;
    private String customerName;
    private String subject;
    private String description;
    private TicketStatus status;
    private TicketPriority priority;
    private String assignedAgentExternalId;
    private String assignedAgentName;
    private List<TicketEventDto> events;
    private List<TicketCommentDto> comments;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * Convert Ticket to TicketResponse.
     * 
     * @param ticket The ticket document
     * @param includeInternalComments Whether to include internal comments (for AGENT/ADMIN)
     */
    public static TicketResponse fromEntity(Ticket ticket, boolean includeInternalComments) {
        List<TicketCommentDto> comments = ticket.getComments() != null
                ? ticket.getComments().stream()
                    .filter(c -> includeInternalComments || !c.isInternal())
                    .map(TicketCommentDto::fromEntity)
                    .collect(Collectors.toList())
                : List.of();

        List<TicketEventDto> events = ticket.getEvents() != null
                ? ticket.getEvents().stream()
                    .map(TicketEventDto::fromEntity)
                    .collect(Collectors.toList())
                : List.of();

        return TicketResponse.builder()
                .id(ticket.getId())
                .customerId(ticket.getCustomerId())
                .customerExternalId(ticket.getCustomerExternalId())
                .customerName(ticket.getCustomerName())
                .subject(ticket.getSubject())
                .description(ticket.getDescription())
                .status(ticket.getStatus())
                .priority(ticket.getPriority())
                .assignedAgentExternalId(ticket.getAssignedAgentExternalId())
                .assignedAgentName(ticket.getAssignedAgentName())
                .events(events)
                .comments(comments)
                .createdAt(ticket.getCreatedAt())
                .updatedAt(ticket.getUpdatedAt())
                .build();
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TicketEventDto {
        private String eventType;
        private String description;
        private String performedBy;
        private String performedByRole;
        private LocalDateTime timestamp;

        public static TicketEventDto fromEntity(TicketEvent event) {
            return TicketEventDto.builder()
                    .eventType(event.getEventType())
                    .description(event.getDescription())
                    .performedBy(event.getPerformedBy())
                    .performedByRole(event.getPerformedByRole())
                    .timestamp(event.getTimestamp())
                    .build();
        }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TicketCommentDto {
        private String id;
        private String content;
        private String authorExternalId;
        private String authorName;
        private String authorRole;
        private boolean internal;
        private LocalDateTime createdAt;

        public static TicketCommentDto fromEntity(TicketComment comment) {
            return TicketCommentDto.builder()
                    .id(comment.getId())
                    .content(comment.getContent())
                    .authorExternalId(comment.getAuthorExternalId())
                    .authorName(comment.getAuthorName())
                    .authorRole(comment.getAuthorRole())
                    .internal(comment.isInternal())
                    .createdAt(comment.getCreatedAt())
                    .build();
        }
    }
}
