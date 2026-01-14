package com.example.supporthub.ticket;

import com.example.supporthub.ticket.dto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;

    @PostMapping
    public ResponseEntity<Map<String, String>> createTicket(
            @Valid @RequestBody CreateTicketRequest request,
            Authentication authentication) {

        String idempotencyKey = ticketService.requestCreateTicket(request, authentication);

        return ResponseEntity
                .status(HttpStatus.ACCEPTED)
                .body(Map.of(
                        "message", "Ticket creation request accepted",
                        "idempotencyKey", idempotencyKey));
    }

    @GetMapping
    public ResponseEntity<Page<TicketResponse>> getTickets(
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) TicketPriority priority,
            @RequestParam(required = false) String customerId,
            Authentication authentication,
            Pageable pageable) {

        Page<TicketResponse> tickets = ticketService.getTickets(
                status, priority, customerId, authentication, pageable);

        return ResponseEntity.ok(tickets);
    }

    @GetMapping("/{id}")
    public ResponseEntity<TicketResponse> getTicketById(
            @PathVariable String id,
            Authentication authentication) {

        TicketResponse ticket = ticketService.getTicketById(id, authentication);
        return ResponseEntity.ok(ticket);
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<TicketResponse> updateTicketStatus(
            @PathVariable String id,
            @Valid @RequestBody UpdateTicketStatusRequest request,
            Authentication authentication) {

        TicketResponse ticket = ticketService.updateTicketStatus(id, request, authentication);
        return ResponseEntity.ok(ticket);
    }

    @PostMapping("/{id}/comments")
    public ResponseEntity<TicketResponse> addComment(
            @PathVariable String id,
            @Valid @RequestBody AddCommentRequest request,
            Authentication authentication) {

        TicketResponse ticket = ticketService.addComment(id, request, authentication);
        return ResponseEntity.ok(ticket);
    }
}
