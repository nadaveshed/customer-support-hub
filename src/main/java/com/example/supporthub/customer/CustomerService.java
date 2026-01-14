package com.example.supporthub.customer;

import com.example.supporthub.common.exception.ConflictException;
import com.example.supporthub.common.exception.NotFoundException;
import com.example.supporthub.customer.dto.CreateCustomerRequest;
import com.example.supporthub.customer.dto.CustomerResponse;
import com.example.supporthub.customer.dto.UpdateCustomerRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class CustomerService {

    private final CustomerRepository customerRepository;

    @Transactional(readOnly = true)
    public CustomerResponse getByExternalId(String externalId) {
        Customer customer = customerRepository.findByExternalId(externalId)
                .orElseThrow(() -> new NotFoundException("Customer not found with externalId: " + externalId));
        return CustomerResponse.fromEntity(customer);
    }

    @Transactional(readOnly = true)
    public CustomerResponse getById(Long id) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Customer not found with id: " + id));
        return CustomerResponse.fromEntity(customer);
    }

    @Transactional(readOnly = true)
    public Customer getEntityByExternalId(String externalId) {
        return customerRepository.findByExternalId(externalId)
                .orElseThrow(() -> new NotFoundException("Customer not found with externalId: " + externalId));
    }

    @Transactional(readOnly = true)
    public Page<CustomerResponse> searchCustomers(String query, Pageable pageable) {
        Page<Customer> customers;
        if (query == null || query.isBlank()) {
            customers = customerRepository.findAll(pageable);
        } else {
            customers = customerRepository.searchByNameOrEmail(query, pageable);
        }
        return customers.map(CustomerResponse::fromEntity);
    }

    @Transactional
    public CustomerResponse createCustomer(CreateCustomerRequest request) {
        if (customerRepository.existsByExternalId(request.getExternalId())) {
            throw new ConflictException("Customer already exists with externalId: " + request.getExternalId());
        }

        if (customerRepository.existsByEmail(request.getEmail())) {
            throw new ConflictException("Customer already exists with email: " + request.getEmail());
        }

        Customer customer = Customer.builder()
                .externalId(request.getExternalId())
                .email(request.getEmail())
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .phone(request.getPhone())
                .company(request.getCompany())
                .openTicketCount(0)
                .build();

        customer = customerRepository.save(customer);
        log.info("Created customer with externalId: {}", customer.getExternalId());
        return CustomerResponse.fromEntity(customer);
    }

    @Transactional
    public CustomerResponse updateOwnProfile(String externalId, UpdateCustomerRequest request) {
        Customer customer = customerRepository.findByExternalId(externalId)
                .orElseThrow(() -> new NotFoundException("Customer not found with externalId: " + externalId));

        return updateCustomer(customer, request);
    }

    @Transactional
    public CustomerResponse updateCustomerById(Long id, UpdateCustomerRequest request) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Customer not found with id: " + id));

        return updateCustomer(customer, request);
    }

    private CustomerResponse updateCustomer(Customer customer, UpdateCustomerRequest request) {
        if (request.getEmail() != null && !request.getEmail().equals(customer.getEmail())) {
            if (customerRepository.existsByEmail(request.getEmail())) {
                throw new ConflictException("Email already in use: " + request.getEmail());
            }
            customer.setEmail(request.getEmail());
        }

        if (request.getFirstName() != null) {
            customer.setFirstName(request.getFirstName());
        }
        if (request.getLastName() != null) {
            customer.setLastName(request.getLastName());
        }
        if (request.getPhone() != null) {
            customer.setPhone(request.getPhone());
        }
        if (request.getCompany() != null) {
            customer.setCompany(request.getCompany());
        }

        customer = customerRepository.save(customer);
        log.info("Updated customer: {}", customer.getId());
        return CustomerResponse.fromEntity(customer);
    }

    @Transactional(readOnly = true)
    public boolean existsByExternalId(String externalId) {
        return customerRepository.existsByExternalId(externalId);
    }

    @Transactional
    public void incrementOpenTicketCount(Long customerId) {
        int updated = customerRepository.incrementOpenTicketCount(customerId);
        if (updated == 0) {
            throw new NotFoundException("Customer not found with id: " + customerId);
        }
    }

    @Transactional
    public void decrementOpenTicketCount(Long customerId) {
        customerRepository.decrementOpenTicketCount(customerId);
    }
}
