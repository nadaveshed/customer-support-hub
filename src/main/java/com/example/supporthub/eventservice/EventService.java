package com.example.supporthub.eventservice;

import com.example.supporthub.ticket.TicketPriority;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class EventService {

    private final EventRepository eventRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public Event createTicketCreationEvent(
            String idempotencyKey,
            Long customerId,
            String customerExternalId,
            String customerName,
            String subject,
            String description,
            TicketPriority priority,
            String createdByExternalId,
            String createdByRole) {

        Map<String, Object> payload = new HashMap<>();
        payload.put("idempotencyKey", idempotencyKey);
        payload.put("customerId", customerId);
        payload.put("customerExternalId", customerExternalId);
        payload.put("customerName", customerName);
        payload.put("subject", subject);
        payload.put("description", description);
        payload.put("priority", priority.name());
        payload.put("createdByExternalId", createdByExternalId);
        payload.put("createdByRole", createdByRole);

        String payloadJson;
        try {
            payloadJson = objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize event payload", e);
        }

        Event event = Event.builder()
                .aggregateType("TICKET")
                .aggregateId(idempotencyKey)
                .eventType(EventType.TICKET_CREATED)
                .payload(payloadJson)
                .status(EventStatus.PENDING)
                .build();

        event = eventRepository.save(event);
        log.debug("Created event: type={}, id={}", event.getEventType(), event.getAggregateId());

        return event;
    }

    public long getPendingEventCount() {
        return eventRepository.countByStatus(EventStatus.PENDING);
    }
}
