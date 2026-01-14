package com.example.supporthub.customer.dto;

import com.example.supporthub.customer.Customer;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * DTO for customer response.
 * Used for both single customer and list responses.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerResponse {

    private Long id;
    private String externalId;
    private String email;
    private String firstName;
    private String lastName;
    private String fullName;
    private String phone;
    private String company;
    private Integer openTicketCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * Converts a Customer entity to a CustomerResponse DTO.
     */
    public static CustomerResponse fromEntity(Customer customer) {
        return CustomerResponse.builder()
                .id(customer.getId())
                .externalId(customer.getExternalId())
                .email(customer.getEmail())
                .firstName(customer.getFirstName())
                .lastName(customer.getLastName())
                .fullName(customer.getFullName())
                .phone(customer.getPhone())
                .company(customer.getCompany())
                .openTicketCount(customer.getOpenTicketCount())
                .createdAt(customer.getCreatedAt())
                .updatedAt(customer.getUpdatedAt())
                .build();
    }
}
