package com.example.supporthub.ticket;

import com.example.supporthub.common.exception.ForbiddenException;
import com.example.supporthub.common.exception.NotFoundException;
import com.example.supporthub.config.SecurityUtils;
import com.example.supporthub.customer.Customer;
import com.example.supporthub.customer.CustomerService;
import com.example.supporthub.eventservice.EventService;
import com.example.supporthub.ticket.dto.CreateTicketRequest;
import com.example.supporthub.ticket.dto.UpdateTicketStatusRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

        @Mock
        private TicketRepository ticketRepository;

        @Mock
        private CustomerService customerService;

        @Mock
        private EventService eventService;

        @Mock
        private SecurityUtils securityUtils;

        @Mock
        private Authentication authentication;

        @InjectMocks
        private TicketService ticketService;

        private Customer testCustomer;

        @BeforeEach
        void setUp() {
                testCustomer = Customer.builder()
                                .id(1L)
                                .externalId("customer-ext-123")
                                .email("test@example.com")
                                .firstName("Test")
                                .lastName("Customer")
                                .openTicketCount(0)
                                .build();
        }

        @Test
        @DisplayName("Should create event when requesting ticket creation")
        void shouldCreateEventForTicketCreation() {
                // Arrange
                CreateTicketRequest request = CreateTicketRequest.builder()
                                .subject("Test Subject")
                                .description("Test Description")
                                .priority(TicketPriority.HIGH)
                                .build();

                when(securityUtils.extractExternalId(authentication)).thenReturn("customer-ext-123");
                when(customerService.getEntityByExternalId("customer-ext-123")).thenReturn(testCustomer);
                doNothing().when(customerService).incrementOpenTicketCount(1L);

                // Act
                String idempotencyKey = ticketService.requestCreateTicket(request, authentication);

                // Assert
                assertThat(idempotencyKey).isNotNull();
                verify(customerService).incrementOpenTicketCount(1L);
                verify(eventService).createTicketCreationEvent(
                                eq(idempotencyKey),
                                eq(1L),
                                eq("customer-ext-123"),
                                eq("Test Customer"),
                                eq("Test Subject"),
                                eq("Test Description"),
                                eq(TicketPriority.HIGH),
                                eq("customer-ext-123"),
                                anyString());
        }

        @Test
        @DisplayName("Should throw NotFoundException when customer doesn't exist")
        void shouldThrowNotFoundWhenCustomerDoesNotExist() {
                // Arrange
                CreateTicketRequest request = CreateTicketRequest.builder()
                                .subject("Test Subject")
                                .description("Test Description")
                                .priority(TicketPriority.HIGH)
                                .build();

                when(securityUtils.extractExternalId(authentication)).thenReturn("unknown-customer");
                when(customerService.getEntityByExternalId("unknown-customer"))
                                .thenThrow(new NotFoundException("Customer not found"));

                // Act & Assert
                assertThatThrownBy(() -> ticketService.requestCreateTicket(request, authentication))
                                .isInstanceOf(NotFoundException.class);
        }

        @Test
        @DisplayName("Should allow owner to access their ticket")
        void shouldAllowOwnerToAccessTicket() {
                // Arrange
                Ticket ticket = Ticket.builder()
                                .id("ticket-123")
                                .customerExternalId("customer-ext-123")
                                .subject("Test")
                                .status(TicketStatus.OPEN)
                                .build();

                when(ticketRepository.findById("ticket-123")).thenReturn(Optional.of(ticket));
                when(securityUtils.extractExternalId(authentication)).thenReturn("customer-ext-123");
                when(securityUtils.isOwnerOrAgent(authentication, "customer-ext-123")).thenReturn(true);
                when(securityUtils.isAdminOrAgent(authentication)).thenReturn(false);

                // Act
                var response = ticketService.getTicketById("ticket-123", authentication);

                // Assert
                assertThat(response.getId()).isEqualTo("ticket-123");
        }

        @Test
        @DisplayName("Should block non-owner customer from accessing ticket (IDOR prevention)")
        void shouldBlockNonOwnerFromAccessingTicket() {
                // Arrange
                Ticket ticket = Ticket.builder()
                                .id("ticket-123")
                                .customerExternalId("other-customer-id")
                                .subject("Test")
                                .status(TicketStatus.OPEN)
                                .build();

                when(ticketRepository.findById("ticket-123")).thenReturn(Optional.of(ticket));
                when(securityUtils.extractExternalId(authentication)).thenReturn("attacker-id");
                when(securityUtils.isOwnerOrAgent(authentication, "other-customer-id")).thenReturn(false);

                // Act & Assert
                assertThatThrownBy(() -> ticketService.getTicketById("ticket-123", authentication))
                                .isInstanceOf(ForbiddenException.class)
                                .hasMessageContaining("Access denied");
        }

        @Test
        @DisplayName("Should allow agent to access any ticket")
        void shouldAllowAgentToAccessAnyTicket() {
                // Arrange
                Ticket ticket = Ticket.builder()
                                .id("ticket-123")
                                .customerExternalId("some-customer")
                                .subject("Test")
                                .status(TicketStatus.OPEN)
                                .build();

                when(ticketRepository.findById("ticket-123")).thenReturn(Optional.of(ticket));
                when(securityUtils.isOwnerOrAgent(authentication, "some-customer")).thenReturn(true);
                when(securityUtils.isAdminOrAgent(authentication)).thenReturn(true);

                // Act
                var response = ticketService.getTicketById("ticket-123", authentication);

                // Assert
                assertThat(response).isNotNull();
        }

        @Test
        @DisplayName("Should decrement open ticket count when closing ticket")
        void shouldDecrementCountWhenClosingTicket() {
                // Arrange
                Ticket ticket = Ticket.builder()
                                .id("ticket-123")
                                .customerId(1L)
                                .customerExternalId("customer-ext-123")
                                .status(TicketStatus.OPEN)
                                .build();

                UpdateTicketStatusRequest request = UpdateTicketStatusRequest.builder()
                                .status(TicketStatus.CLOSED)
                                .build();

                when(ticketRepository.findById("ticket-123")).thenReturn(Optional.of(ticket));
                when(securityUtils.isOwnerOrAgent(authentication, "customer-ext-123")).thenReturn(true);
                when(securityUtils.extractExternalId(authentication)).thenReturn("customer-ext-123");
                when(securityUtils.isAdminOrAgent(authentication)).thenReturn(false);
                when(ticketRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

                // Act
                ticketService.updateTicketStatus("ticket-123", request, authentication);

                // Assert
                verify(customerService).decrementOpenTicketCount(1L);
        }
}
