package com.example.supporthub.eventservice;

import com.example.supporthub.customer.CustomerRepository;
import com.example.supporthub.ticket.Ticket;
import com.example.supporthub.ticket.TicketRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventProcessorTest {

        @Mock
        private EventRepository eventRepository;

        @Mock
        private TicketRepository ticketRepository;

        @Mock
        private CustomerRepository customerRepository;

        @InjectMocks
        private EventProcessor processor;

        private ObjectMapper objectMapper = new ObjectMapper();

        @BeforeEach
        void setUp() {
                ReflectionTestUtils.setField(processor, "objectMapper", objectMapper);
                ReflectionTestUtils.setField(processor, "enabled", true);
                ReflectionTestUtils.setField(processor, "maxRetryCount", 3);
                ReflectionTestUtils.setField(processor, "batchSize", 10);
        }

        @Test
        @DisplayName("Should create ticket in MongoDB when processing TICKET_CREATED event")
        void shouldCreateTicketWhenProcessingEvent() throws Exception {
                // Arrange
                String idempotencyKey = "test-key-123";
                Event event = createTicketCreatedEvent(idempotencyKey);

                when(eventRepository.findPendingEventsForProcessing(anyInt()))
                                .thenReturn(List.of(event));
                when(ticketRepository.existsByIdempotencyKey(idempotencyKey))
                                .thenReturn(false);
                when(ticketRepository.save(any(Ticket.class)))
                                .thenAnswer(inv -> inv.getArgument(0));

                // Act
                processor.processEvents();

                // Assert
                verify(ticketRepository).save(any(Ticket.class));
                assertThat(event.getStatus()).isEqualTo(EventStatus.COMPLETED);
        }

        @Test
        @DisplayName("Should skip ticket creation if idempotency key already exists (duplicate handling)")
        void shouldSkipDuplicateTicketCreation() throws Exception {
                // Arrange
                String idempotencyKey = "duplicate-key";
                Event event = createTicketCreatedEvent(idempotencyKey);

                when(eventRepository.findPendingEventsForProcessing(anyInt()))
                                .thenReturn(List.of(event));
                when(ticketRepository.existsByIdempotencyKey(idempotencyKey))
                                .thenReturn(true); // Ticket already exists

                // Act
                processor.processEvents();

                // Assert - ticket should NOT be saved again
                verify(ticketRepository, never()).save(any(Ticket.class));
                // But event should be marked as completed
                assertThat(event.getStatus()).isEqualTo(EventStatus.COMPLETED);
        }

        @Test
        @DisplayName("Should retry on failure and mark as FAILED after max retries")
        void shouldRetryAndMarkFailedAfterMaxRetries() throws Exception {
                // Arrange
                Event event = createTicketCreatedEvent("retry-test");
                event.setRetryCount(2); // Already retried twice

                when(eventRepository.findPendingEventsForProcessing(anyInt()))
                                .thenReturn(List.of(event));
                when(ticketRepository.existsByIdempotencyKey(any()))
                                .thenReturn(false);
                when(ticketRepository.save(any()))
                                .thenThrow(new RuntimeException("MongoDB connection failed"));

                // Act
                processor.processEvents();

                // Assert - should be marked as FAILED after 3rd retry
                assertThat(event.getStatus()).isEqualTo(EventStatus.FAILED);
                assertThat(event.getRetryCount()).isEqualTo(3);
                assertThat(event.getLastError()).contains("MongoDB connection failed");
        }

        @Test
        @DisplayName("Should trigger compensation when event permanently fails")
        void shouldTriggerCompensationOnPermanentFailure() throws Exception {
                // Arrange
                Event event = createTicketCreatedEvent("compensation-test");
                event.setRetryCount(2); // Will fail on 3rd try

                when(eventRepository.findPendingEventsForProcessing(anyInt()))
                                .thenReturn(List.of(event));
                when(ticketRepository.existsByIdempotencyKey(any()))
                                .thenReturn(false);
                when(ticketRepository.save(any()))
                                .thenThrow(new RuntimeException("Permanent failure"));

                // Act
                processor.processEvents();

                // Assert - compensation should decrement open ticket count
                verify(customerRepository).decrementOpenTicketCount(100L);
        }

        @Test
        @DisplayName("Should not process events when disabled")
        void shouldNotProcessWhenDisabled() {
                // Arrange
                ReflectionTestUtils.setField(processor, "enabled", false);

                // Act
                processor.processEvents();

                // Assert
                verify(eventRepository, never()).findPendingEventsForProcessing(anyInt());
        }

        @Test
        @DisplayName("Should increment retry count on transient failure")
        void shouldIncrementRetryCountOnTransientFailure() throws Exception {
                // Arrange
                Event event = createTicketCreatedEvent("transient-failure");
                event.setRetryCount(0);

                when(eventRepository.findPendingEventsForProcessing(anyInt()))
                                .thenReturn(List.of(event));
                when(ticketRepository.existsByIdempotencyKey(any()))
                                .thenReturn(false);
                when(ticketRepository.save(any()))
                                .thenThrow(new RuntimeException("Transient error"));

                // Act
                processor.processEvents();

                // Assert - should increment retry but not mark as failed yet
                assertThat(event.getRetryCount()).isEqualTo(1);
                assertThat(event.getStatus()).isEqualTo(EventStatus.PENDING);
        }

        private Event createTicketCreatedEvent(String idempotencyKey) throws Exception {
                Map<String, Object> payload = new HashMap<>();
                payload.put("idempotencyKey", idempotencyKey);
                payload.put("customerId", 100L);
                payload.put("customerExternalId", "customer-ext-id");
                payload.put("customerName", "Test Customer");
                payload.put("subject", "Test Subject");
                payload.put("description", "Test Description");
                payload.put("priority", "HIGH");
                payload.put("createdByExternalId", "customer-ext-id");
                payload.put("createdByRole", "CUSTOMER");

                return Event.builder()
                                .id(1L)
                                .aggregateType("TICKET")
                                .aggregateId(idempotencyKey)
                                .eventType(EventType.TICKET_CREATED)
                                .payload(objectMapper.writeValueAsString(payload))
                                .status(EventStatus.PENDING)
                                .retryCount(0)
                                .build();
        }
}
