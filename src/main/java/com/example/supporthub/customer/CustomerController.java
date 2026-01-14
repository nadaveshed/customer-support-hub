package com.example.supporthub.customer;

import com.example.supporthub.config.SecurityUtils;
import com.example.supporthub.customer.dto.CreateCustomerRequest;
import com.example.supporthub.customer.dto.CustomerResponse;
import com.example.supporthub.customer.dto.UpdateCustomerRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/customers")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;
    private final SecurityUtils securityUtils;

    @GetMapping("/me")
    public ResponseEntity<CustomerResponse> getOwnProfile(Authentication authentication) {
        String externalId = securityUtils.extractExternalId(authentication);
        CustomerResponse customer = customerService.getByExternalId(externalId);
        return ResponseEntity.ok(customer);
    }

    @PutMapping("/me")
    public ResponseEntity<CustomerResponse> updateOwnProfile(
            Authentication authentication,
            @Valid @RequestBody UpdateCustomerRequest request) {
        String externalId = securityUtils.extractExternalId(authentication);
        CustomerResponse customer = customerService.updateOwnProfile(externalId, request);
        return ResponseEntity.ok(customer);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('AGENT', 'ADMIN')")
    public ResponseEntity<Page<CustomerResponse>> searchCustomers(
            @RequestParam(required = false) String query,
            Pageable pageable) {
        Page<CustomerResponse> customers = customerService.searchCustomers(query, pageable);
        return ResponseEntity.ok(customers);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('AGENT', 'ADMIN')")
    public ResponseEntity<CustomerResponse> getCustomerById(@PathVariable Long id) {
        CustomerResponse customer = customerService.getById(id);
        return ResponseEntity.ok(customer);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CustomerResponse> createCustomer(
            @Valid @RequestBody CreateCustomerRequest request) {
        CustomerResponse customer = customerService.createCustomer(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(customer);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CustomerResponse> updateCustomerById(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCustomerRequest request) {
        CustomerResponse customer = customerService.updateCustomerById(id, request);
        return ResponseEntity.ok(customer);
    }
}
