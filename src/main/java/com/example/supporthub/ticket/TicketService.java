package com.example.supporthub.ticket;

import com.example.supporthub.common.exception.ForbiddenException;
import com.example.supporthub.common.exception.NotFoundException;
import com.example.supporthub.config.SecurityUtils;
import com.example.supporthub.customer.Customer;
import com.example.supporthub.customer.CustomerService;
import com.example.supporthub.eventservice.EventService;
import com.example.supporthub.ticket.dto.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TicketService {

    private final TicketRepository ticketRepository;
    private final CustomerService customerService;
    private final EventService eventService;
    private final SecurityUtils securityUtils;

    @Transactional
    public String requestCreateTicket(CreateTicketRequest request, Authentication authentication) {
        String externalId = securityUtils.extractExternalId(authentication);
        String role = extractRole(authentication);

        Customer customer = customerService.getEntityByExternalId(externalId);
        String idempotencyKey = UUID.randomUUID().toString();

        customerService.incrementOpenTicketCount(customer.getId());

        eventService.createTicketCreationEvent(
                idempotencyKey,
                customer.getId(),
                customer.getExternalId(),
                customer.getFullName(),
                request.getSubject(),
                request.getDescription(),
                request.getPriority(),
                externalId,
                role);

        log.info("Created event for ticket creation. IdempotencyKey: {}, CustomerId: {}",
                idempotencyKey, customer.getId());

        return idempotencyKey;
    }

    public TicketResponse getTicketById(String ticketId, Authentication authentication) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new NotFoundException("Ticket not found: " + ticketId));

        validateTicketAccess(ticket, authentication);

        boolean includeInternal = securityUtils.isAdminOrAgent(authentication);
        return TicketResponse.fromEntity(ticket, includeInternal);
    }

    public Page<TicketResponse> getTickets(
            TicketStatus status,
            TicketPriority priority,
            String customerId,
            Authentication authentication,
            Pageable pageable) {

        boolean isAdminOrAgent = securityUtils.isAdminOrAgent(authentication);
        String externalId = securityUtils.extractExternalId(authentication);

        Page<Ticket> tickets;

        if (isAdminOrAgent) {
            if (customerId != null) {
                tickets = ticketRepository.findByCustomerExternalId(customerId, pageable);
            } else if (status != null && priority != null) {
                tickets = ticketRepository.findByStatusAndPriority(status, priority, pageable);
            } else if (status != null) {
                tickets = ticketRepository.findByStatus(status, pageable);
            } else if (priority != null) {
                tickets = ticketRepository.findByPriority(priority, pageable);
            } else {
                tickets = ticketRepository.findAll(pageable);
            }
        } else {
            if (status != null) {
                tickets = ticketRepository.findByCustomerExternalIdAndStatus(externalId, status, pageable);
            } else {
                tickets = ticketRepository.findByCustomerExternalId(externalId, pageable);
            }
        }

        return tickets.map(t -> TicketResponse.fromEntity(t, isAdminOrAgent));
    }

    @Transactional
    public TicketResponse updateTicketStatus(
            String ticketId,
            UpdateTicketStatusRequest request,
            Authentication authentication) {

        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new NotFoundException("Ticket not found: " + ticketId));

        validateTicketAccess(ticket, authentication);

        String externalId = securityUtils.extractExternalId(authentication);
        String role = extractRole(authentication);

        TicketStatus oldStatus = ticket.getStatus();
        TicketStatus newStatus = request.getStatus();

        ticket.addEvent(TicketEvent.statusChanged(externalId, role, oldStatus, newStatus));
        ticket.setStatus(newStatus);
        ticket.setUpdatedAt(LocalDateTime.now());

        if (!oldStatus.equals(TicketStatus.CLOSED) && !oldStatus.equals(TicketStatus.RESOLVED)
                && (newStatus == TicketStatus.CLOSED || newStatus == TicketStatus.RESOLVED)) {
            customerService.decrementOpenTicketCount(ticket.getCustomerId());
        }

        if ((oldStatus == TicketStatus.CLOSED || oldStatus == TicketStatus.RESOLVED)
                && newStatus != TicketStatus.CLOSED && newStatus != TicketStatus.RESOLVED) {
            customerService.incrementOpenTicketCount(ticket.getCustomerId());
        }

        ticket = ticketRepository.save(ticket);
        log.info("Updated ticket {} status from {} to {}", ticketId, oldStatus, newStatus);

        boolean includeInternal = securityUtils.isAdminOrAgent(authentication);
        return TicketResponse.fromEntity(ticket, includeInternal);
    }

    public TicketResponse addComment(
            String ticketId,
            AddCommentRequest request,
            Authentication authentication) {

        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new NotFoundException("Ticket not found: " + ticketId));

        validateTicketAccess(ticket, authentication);

        String externalId = securityUtils.extractExternalId(authentication);
        String role = extractRole(authentication);
        boolean isAdminOrAgent = securityUtils.isAdminOrAgent(authentication);

        boolean isInternal = request.isInternal() && isAdminOrAgent;

        TicketComment comment = TicketComment.builder()
                .id(UUID.randomUUID().toString())
                .content(request.getContent())
                .authorExternalId(externalId)
                .authorName(externalId)
                .authorRole(role)
                .internal(isInternal)
                .createdAt(LocalDateTime.now())
                .build();

        ticket.addComment(comment);

        String preview = request.getContent().length() > 50
                ? request.getContent().substring(0, 50) + "..."
                : request.getContent();
        ticket.addEvent(TicketEvent.commentAdded(externalId, role, preview));

        ticket.setUpdatedAt(LocalDateTime.now());
        ticket = ticketRepository.save(ticket);

        log.info("Added {} comment to ticket {}", isInternal ? "internal" : "public", ticketId);

        return TicketResponse.fromEntity(ticket, isAdminOrAgent);
    }

    private void validateTicketAccess(Ticket ticket, Authentication authentication) {
        String externalId = securityUtils.extractExternalId(authentication);

        if (!securityUtils.isOwnerOrAgent(authentication, ticket.getCustomerExternalId())) {
            throw new ForbiddenException("Access denied to ticket: " + ticket.getId());
        }
    }

    private String extractRole(Authentication authentication) {
        if (authentication == null || authentication.getAuthorities() == null) {
            return "UNKNOWN";
        }

        return authentication.getAuthorities().stream()
                .map(a -> a.getAuthority())
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring(5))
                .findFirst()
                .orElse("UNKNOWN");
    }
}
