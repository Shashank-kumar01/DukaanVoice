package com.dukaanvoice.service;

import com.dukaanvoice.dto.CustomerCreateRequest;
import com.dukaanvoice.dto.CustomerResponse;
import com.dukaanvoice.dto.CustomerSummaryResponse;
import com.dukaanvoice.dto.CustomerUpdateRequest;

import java.util.List;

public interface CustomerService {
    CustomerResponse createCustomer(CustomerCreateRequest request);
    CustomerResponse updateCustomer(Long customerId, CustomerUpdateRequest request);
    CustomerSummaryResponse getCustomerDetails(Long customerId);
    List<CustomerSummaryResponse> getAllCustomers(String search);
    void deleteCustomer(Long customerId);
}
