package com.dukaanvoice.controller;

import com.dukaanvoice.dto.CustomerCreateRequest;
import com.dukaanvoice.dto.CustomerResponse;
import com.dukaanvoice.dto.CustomerSummaryResponse;
import com.dukaanvoice.dto.CustomerUpdateRequest;
import com.dukaanvoice.service.CustomerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PostMapping
    public ResponseEntity<CustomerResponse> createCustomer(@Valid @RequestBody CustomerCreateRequest request) {
        CustomerResponse response = customerService.createCustomer(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<CustomerSummaryResponse>> getAllCustomers(
            @RequestParam(name = "search", required = false) String search) {
        List<CustomerSummaryResponse> customers = customerService.getAllCustomers(search);
        return ResponseEntity.ok(customers);
    }

    @GetMapping("/{id}")
    public ResponseEntity<CustomerSummaryResponse> getCustomerById(@PathVariable("id") Long id) {
        CustomerSummaryResponse customer = customerService.getCustomerDetails(id);
        return ResponseEntity.ok(customer);
    }

    @PutMapping("/{id}")
    public ResponseEntity<CustomerResponse> updateCustomer(
            @PathVariable("id") Long id,
            @Valid @RequestBody CustomerUpdateRequest request) {
        CustomerResponse updated = customerService.updateCustomer(id, request);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCustomer(@PathVariable("id") Long id) {
        customerService.deleteCustomer(id);
        return ResponseEntity.noContent().build();
    }
}
