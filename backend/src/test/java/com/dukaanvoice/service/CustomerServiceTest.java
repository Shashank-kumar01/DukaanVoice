package com.dukaanvoice.service;

import com.dukaanvoice.dto.CustomerCreateRequest;
import com.dukaanvoice.dto.CustomerResponse;
import com.dukaanvoice.dto.CustomerSummaryResponse;
import com.dukaanvoice.entity.Customer;
import com.dukaanvoice.entity.User;
import com.dukaanvoice.exception.ResourceNotFoundException;
import com.dukaanvoice.repository.CustomerBalanceProjection;
import com.dukaanvoice.repository.CustomerRepository;
import com.dukaanvoice.repository.LedgerEntryRepository;
import com.dukaanvoice.repository.SingleCustomerBalanceProjection;
import com.dukaanvoice.security.SecurityUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private SecurityUtils securityUtils;

    @InjectMocks
    private CustomerServiceImpl customerService;

    private User sampleUser;
    private Customer sampleCustomer;

    @BeforeEach
    void setUp() {
        sampleUser = new User("vendor@example.com", "hash", "Vendor Ram", "Ram Kirana", "9876543210", "hi");
        sampleUser.setId(101L);

        sampleCustomer = new Customer(sampleUser, "Priya Sharma", "9823456789", "Delhi Gali 4", "Regular customer");
        sampleCustomer.setId(201L);
    }

    @Test
    @DisplayName("Should create customer scoped to current user")
    void testCreateCustomer() {
        when(securityUtils.getCurrentUser()).thenReturn(sampleUser);
        when(customerRepository.save(any(Customer.class))).thenReturn(sampleCustomer);

        CustomerCreateRequest request = new CustomerCreateRequest("Priya Sharma", "9823456789", "Delhi Gali 4", "Regular customer");
        CustomerResponse response = customerService.createCustomer(request);

        assertNotNull(response);
        assertEquals(201L, response.getId());
        assertEquals("Priya Sharma", response.getName());
        verify(customerRepository, times(1)).save(any(Customer.class));
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException if customer belongs to another user")
    void testCustomerMultiTenancyIsolation() {
        when(securityUtils.getCurrentUserId()).thenReturn(101L);
        when(customerRepository.findByIdAndUserId(999L, 101L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> customerService.getCustomerDetails(999L));
    }

    @Test
    @DisplayName("Should compute outstanding balance as credit minus payment")
    void testCustomerBalanceCalculation() {
        when(securityUtils.getCurrentUserId()).thenReturn(101L);
        when(customerRepository.findByIdAndUserId(201L, 101L)).thenReturn(Optional.of(sampleCustomer));

        SingleCustomerBalanceProjection projection = new SingleCustomerBalanceProjection() {
            @Override
            public BigDecimal getTotalCredit() {
                return new BigDecimal("1500.00");
            }

            @Override
            public BigDecimal getTotalPayment() {
                return new BigDecimal("600.00");
            }

            @Override
            public Long getEntryCount() {
                return 4L;
            }

            @Override
            public LocalDateTime getLastTransaction() {
                return LocalDateTime.now();
            }
        };

        when(ledgerEntryRepository.findBalanceByUserIdAndCustomerId(101L, 201L)).thenReturn(projection);

        CustomerSummaryResponse summary = customerService.getCustomerDetails(201L);

        assertNotNull(summary);
        assertEquals(new BigDecimal("900.00"), summary.getOutstandingBalance());
        assertEquals(new BigDecimal("1500.00"), summary.getTotalCreditGiven());
        assertEquals(new BigDecimal("600.00"), summary.getTotalPaymentReceived());
        assertEquals(4L, summary.getTransactionCount());
        assertFalse(summary.isArchived());
    }

    @Test
    @DisplayName("Should safely archive customer rather than deleting records")
    void testDeleteCustomer_SoftDeletes() {
        when(securityUtils.getCurrentUserId()).thenReturn(101L);
        when(customerRepository.findByIdAndUserId(201L, 101L)).thenReturn(Optional.of(sampleCustomer));

        customerService.deleteCustomer(201L);

        assertTrue(sampleCustomer.isArchived());
        assertNotNull(sampleCustomer.getArchivedAt());
        verify(customerRepository, times(1)).save(sampleCustomer);
        verify(customerRepository, never()).delete(any());
        verify(customerRepository, never()).deleteById(any());
    }

    @Test
    @DisplayName("Should reject updating an archived customer")
    void testUpdateCustomer_RejectsArchivedCustomer() {
        sampleCustomer.setArchived(true);
        sampleCustomer.setArchivedAt(LocalDateTime.now());

        when(securityUtils.getCurrentUserId()).thenReturn(101L);
        when(customerRepository.findByIdAndUserId(201L, 101L)).thenReturn(Optional.of(sampleCustomer));

        com.dukaanvoice.dto.CustomerUpdateRequest updateReq = new com.dukaanvoice.dto.CustomerUpdateRequest(
                "Updated Name", "9876543210", "New Address", "Notes"
        );

        assertThrows(com.dukaanvoice.exception.InvalidTransactionException.class,
                () -> customerService.updateCustomer(201L, updateReq));
    }

    @Test
    @DisplayName("Should return only active non-archived customers when listing all")
    void testGetAllCustomers_ExcludesArchived() {
        when(securityUtils.getCurrentUserId()).thenReturn(101L);
        when(customerRepository.findByUserIdAndArchivedFalseOrderByNameAsc(101L))
                .thenReturn(List.of(sampleCustomer));
        when(ledgerEntryRepository.findCustomerBalancesByUserId(101L))
                .thenReturn(Collections.emptyList());

        List<CustomerSummaryResponse> activeList = customerService.getAllCustomers(null);

        assertEquals(1, activeList.size());
        assertEquals("Priya Sharma", activeList.get(0).getName());
        verify(customerRepository, times(1)).findByUserIdAndArchivedFalseOrderByNameAsc(101L);
    }
}
