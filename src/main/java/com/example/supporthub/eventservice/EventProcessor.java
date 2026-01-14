package com.example.supporthub.eventservice;

import com.example.supporthub.customer.CustomerRepository;
import com.example.supporthub.ticket.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class EventProcessor {

    private final EventRepository eventRepository;
    private final TicketRepository ticketRepository;
    private final CustomerRepository customerRepository;
    private final ObjectMapper objectMapper;

    @Value("${eventservice.processor.enabled:true}")
    private boolean enabled;

    @Value("${eventservice.processor.max-retry-count:5}")
    private int maxRetryCount;

    @Value("${eventservice.processor.batch-size:50}")
    private int batchSize;

    @Scheduled(fixedDelayString = "${eventservice.processor.fixed-delay-ms:1000}")
    @Transactional
    public void processEvents() {
        if (!enabled) {
            return;
        }

        List<Event> pendingEvents = eventRepository.findPendingEventsForProcessing(batchSize);

        if (pendingEvents.isEmpty()) {
            return;
        }

        log.debug("Processing {} events", pendingEvents.size());

        for (Event event : pendingEvents) {
            try {
                processEvent(event);
                event.markCompleted();
                eventRepository.save(event);
                log.info("Successfully processed event: type={}, id={}",
                        event.getEventType(), event.getAggregateId());
            } catch (Exception e) {
                handleFailure(event, e);
            }
        }
    }

    private void processEvent(Event event) throws Exception {
        switch (event.getEventType()) {
            case TICKET_CREATED -> processTicketCreated(event);
            default -> throw new IllegalArgumentException("Unknown event type: " + event.getEventType());
        }
    }

    private void processTicketCreated(Event event) throws Exception {
        Map<String, Object> payload = objectMapper.readValue(
                event.getPayload(),
                new TypeReference<Map<String, Object>>() {
                });

        String idempotencyKey = (String) payload.get("idempotencyKey");

        if (ticketRepository.existsByIdempotencyKey(idempotencyKey)) {
            log.info("Ticket already exists with idempotency key: {}. Skipping.", idempotencyKey);
            return;
        }

        Long customerId = ((Number) payload.get("customerId")).longValue();
        String customerExternalId = (String) payload.get("customerExternalId");
        String customerName = (String) payload.get("customerName");
        String subject = (String) payload.get("subject");
        String description = (String) payload.get("description");
        TicketPriority priority = TicketPriority.valueOf((String) payload.get("priority"));
        String createdByExternalId = (String) payload.get("createdByExternalId");
        String createdByRole = (String) payload.get("createdByRole");

        Ticket ticket = Ticket.builder()
                .idempotencyKey(idempotencyKey)
                .customerId(customerId)
                .customerExternalId(customerExternalId)
                .customerName(customerName)
                .subject(subject)
                .description(description)
                .status(TicketStatus.OPEN)
                .priority(priority)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        ticket.addEvent(TicketEvent.created(createdByExternalId, createdByRole));

        ticketRepository.save(ticket);
        log.info("Created ticket in MongoDB: id={}, idempotencyKey={}", ticket.getId(), idempotencyKey);
    }

    private void handleFailure(Event event, Exception e) {
        log.error("Failed to process event: type={}, id={}, error={}",
                event.getEventType(), event.getAggregateId(), e.getMessage());

        event.recordFailure(e.getMessage());

        if (event.getRetryCount() >= maxRetryCount) {
            event.markFailed(e.getMessage());
            log.error("Event permanently failed after {} retries: type={}, id={}",
                    maxRetryCount, event.getEventType(), event.getAggregateId());

            triggerCompensation(event);
        }

        eventRepository.save(event);
    }

    private void triggerCompensation(Event event) {
        try {
            if (event.getEventType() == EventType.TICKET_CREATED) {
                Map<String, Object> payload = objectMapper.readValue(
                        event.getPayload(),
                        new TypeReference<Map<String, Object>>() {
                        });
                Long customerId = ((Number) payload.get("customerId")).longValue();

                customerRepository.decrementOpenTicketCount(customerId);
                log.info("Compensation: Decremented openTicketCount for customer {}", customerId);
            }
        } catch (Exception e) {
            log.error("Failed to execute compensation for event {}: {}",
                    event.getAggregateId(), e.getMessage());
        }
    }

    public void triggerProcessing() {
        processEvents();
    }
}
