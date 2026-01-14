package com.example.supporthub.customer;

import com.example.supporthub.config.SecurityConfig;
import com.example.supporthub.config.JwtAuthConverter;
import com.example.supporthub.config.SecurityUtils;
import com.example.supporthub.customer.dto.CustomerResponse;
import com.example.supporthub.customer.dto.UpdateCustomerRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Security-aware controller tests for CustomerController.
 * 
 * Tests role-based access control and IDOR prevention at the controller level.
 */
@WebMvcTest(CustomerController.class)
@Import({SecurityConfig.class, JwtAuthConverter.class, SecurityUtils.class})
class CustomerControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private CustomerService customerService;

    // Helper methods to create JWT with proper authorities
    private JwtRequestPostProcessor customerJwt(String subject) {
        return jwt()
                .jwt(j -> j.subject(subject).claim("roles", java.util.List.of("CUSTOMER")))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }

    private JwtRequestPostProcessor agentJwt(String subject) {
        return jwt()
                .jwt(j -> j.subject(subject).claim("roles", java.util.List.of("AGENT")))
                .authorities(new SimpleGrantedAuthority("ROLE_AGENT"));
    }

    private JwtRequestPostProcessor adminJwt(String subject) {
        return jwt()
                .jwt(j -> j.subject(subject).claim("roles", java.util.List.of("ADMIN")))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    @Test
    @DisplayName("Should return 401 when accessing without authentication")
    void shouldReturn401WithoutAuth() throws Exception {
        mockMvc.perform(get("/api/customers/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CUSTOMER should be able to access their own profile")
    void customerShouldAccessOwnProfile() throws Exception {
        // Arrange
        CustomerResponse response = CustomerResponse.builder()
                .id(1L)
                .externalId("customer-123")
                .email("customer@example.com")
                .firstName("John")
                .lastName("Doe")
                .openTicketCount(2)
                .createdAt(LocalDateTime.now())
                .build();

        when(customerService.getByExternalId("customer-123")).thenReturn(response);

        // Act & Assert
        mockMvc.perform(get("/api/customers/me").with(customerJwt("customer-123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("customer@example.com"));
    }

    @Test
    @DisplayName("CUSTOMER should NOT be able to list all customers")
    void customerShouldNotListAllCustomers() throws Exception {
        mockMvc.perform(get("/api/customers").with(customerJwt("customer-123")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("AGENT should be able to list all customers")
    void agentShouldListAllCustomers() throws Exception {
        mockMvc.perform(get("/api/customers").with(agentJwt("agent-123")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("ADMIN should be able to list all customers")
    void adminShouldListAllCustomers() throws Exception {
        mockMvc.perform(get("/api/customers").with(adminJwt("admin-123")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("CUSTOMER should NOT be able to access other customer by ID")
    void customerShouldNotAccessOtherCustomerById() throws Exception {
        mockMvc.perform(get("/api/customers/999").with(customerJwt("customer-123")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("AGENT should be able to access customer by ID")
    void agentShouldAccessCustomerById() throws Exception {
        CustomerResponse response = CustomerResponse.builder()
                .id(999L)
                .externalId("other-customer")
                .email("other@example.com")
                .firstName("Other")
                .lastName("Customer")
                .build();

        when(customerService.getById(999L)).thenReturn(response);

        mockMvc.perform(get("/api/customers/999").with(agentJwt("agent-123")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("CUSTOMER should be able to update their own profile")
    void customerShouldUpdateOwnProfile() throws Exception {
        UpdateCustomerRequest request = UpdateCustomerRequest.builder()
                .firstName("Updated")
                .lastName("Name")
                .build();

        CustomerResponse response = CustomerResponse.builder()
                .id(1L)
                .externalId("customer-123")
                .firstName("Updated")
                .lastName("Name")
                .build();

        when(customerService.updateOwnProfile(eq("customer-123"), any())).thenReturn(response);

        mockMvc.perform(put("/api/customers/me")
                        .with(customerJwt("customer-123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Updated"));
    }

    @Test
    @DisplayName("Only ADMIN should be able to create customers")
    void onlyAdminShouldCreateCustomers() throws Exception {
        String customerJson = """
            {
                "externalId": "new-customer",
                "email": "new@example.com",
                "firstName": "New",
                "lastName": "Customer"
            }
            """;

        // CUSTOMER cannot create
        mockMvc.perform(post("/api/customers")
                        .with(customerJwt("customer-123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(customerJson))
                .andExpect(status().isForbidden());

        // AGENT cannot create
        mockMvc.perform(post("/api/customers")
                        .with(agentJwt("agent-123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(customerJson))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should return validation errors for invalid create request as ADMIN")
    void shouldReturnValidationErrorsForInvalidCreate() throws Exception {
        // Test validation on create endpoint (requires ADMIN role)
        // Missing required fields: externalId, firstName, lastName (email format ok but required missing)
        String invalidRequest = """
            {
                "email": "valid@email.com"
            }
            """;

        mockMvc.perform(post("/api/customers")
                        .with(adminJwt("admin-123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest());
    }
}
