package com.dukaanvoice.service;

import com.dukaanvoice.dto.LedgerEntryCreateRequest;
import com.dukaanvoice.dto.LedgerEntryResponse;
import com.dukaanvoice.entity.Customer;
import com.dukaanvoice.entity.LedgerEntry;
import com.dukaanvoice.entity.LedgerEntryType;
import com.dukaanvoice.entity.User;
import com.dukaanvoice.exception.InvalidTransactionException;
import com.dukaanvoice.exception.ResourceNotFoundException;
import com.dukaanvoice.repository.CustomerRepository;
import com.dukaanvoice.repository.LedgerEntryRepository;
import com.dukaanvoice.security.SecurityUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LedgerServiceTest {

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private SecurityUtils securityUtils;

    @InjectMocks
    private LedgerServiceImpl ledgerService;

    private User sampleUser;
    private Customer sampleCustomer;

    @BeforeEach
    void setUp() {
        sampleUser = new User("shopkeeper@example.com", "pass", "Ramesh Kumar", "Ramesh Kirana", "9876543210", "hi");
        sampleUser.setId(1L);

        sampleCustomer = new Customer(sampleUser, "Amit Patel", "9834567890", "Delhi", "Regular buyer");
        sampleCustomer.setId(10L);
    }

    @Test
    @DisplayName("Should successfully record CREDIT_GIVEN entry")
    void testCreateCreditEntry() {
        when(securityUtils.getCurrentUser()).thenReturn(sampleUser);
        when(customerRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(sampleCustomer));

        LedgerEntry savedEntry = new LedgerEntry(
                sampleUser,
                sampleCustomer,
                LedgerEntryType.CREDIT_GIVEN,
                new BigDecimal("500.00"),
                "5kg Flour & 1L Cooking Oil",
                Instant.now(),
                "TXN-001"
        );
        savedEntry.setId(55L);

        when(ledgerEntryRepository.findByUserIdAndIdempotencyKey(1L, "TXN-001")).thenReturn(Optional.empty());
        when(ledgerEntryRepository.save(any(LedgerEntry.class))).thenReturn(savedEntry);

        LedgerEntryCreateRequest request = new LedgerEntryCreateRequest(
                10L,
                LedgerEntryType.CREDIT_GIVEN,
                new BigDecimal("500.00"),
                "5kg Flour & 1L Cooking Oil",
                LocalDateTime.now(),
                "TXN-001"
        );

        LedgerEntryResponse response = ledgerService.createLedgerEntry(request);

        assertNotNull(response);
        assertEquals(55L, response.getId());
        assertEquals(LedgerEntryType.CREDIT_GIVEN, response.getEntryType());
        assertEquals(new BigDecimal("500.00"), response.getAmount());
        assertEquals("Amit Patel", response.getCustomerName());
    }

    @Test
    @DisplayName("Should reject zero or negative transaction amounts")
    void testRejectZeroOrNegativeAmounts() {
        when(securityUtils.getCurrentUser()).thenReturn(sampleUser);

        LedgerEntryCreateRequest zeroRequest = new LedgerEntryCreateRequest(
                10L,
                LedgerEntryType.CREDIT_GIVEN,
                BigDecimal.ZERO,
                "Zero amount test",
                LocalDateTime.now(),
                null
        );

        assertThrows(InvalidTransactionException.class, () -> ledgerService.createLedgerEntry(zeroRequest));

        LedgerEntryCreateRequest negativeRequest = new LedgerEntryCreateRequest(
                10L,
                LedgerEntryType.PAYMENT_RECEIVED,
                new BigDecimal("-50.00"),
                "Negative amount test",
                LocalDateTime.now(),
                null
        );

        assertThrows(InvalidTransactionException.class, () -> ledgerService.createLedgerEntry(negativeRequest));
    }

    @Test
    @DisplayName("Should prevent transaction on customer owned by another user")
    void testRejectTransactionOnForeignCustomer() {
        when(securityUtils.getCurrentUser()).thenReturn(sampleUser);
        when(customerRepository.findByIdAndUserId(99L, 1L)).thenReturn(Optional.empty());

        LedgerEntryCreateRequest request = new LedgerEntryCreateRequest(
                99L,
                LedgerEntryType.CREDIT_GIVEN,
                new BigDecimal("100.00"),
                "Foreign customer",
                LocalDateTime.now(),
                null
        );

        assertThrows(ResourceNotFoundException.class, () -> ledgerService.createLedgerEntry(request));
    }

    @Test
    @DisplayName("Should return existing transaction if idempotency key matches (no duplicates)")
    void testIdempotencyHandling() {
        when(securityUtils.getCurrentUser()).thenReturn(sampleUser);
        when(customerRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(sampleCustomer));

        LedgerEntry existingEntry = new LedgerEntry(
                sampleUser,
                sampleCustomer,
                LedgerEntryType.PAYMENT_RECEIVED,
                new BigDecimal("300.00"),
                "UPI Payment",
                Instant.now(),
                "IDEM-PAY-99"
        );
        existingEntry.setId(105L);

        when(ledgerEntryRepository.findByUserIdAndIdempotencyKey(1L, "IDEM-PAY-99"))
                .thenReturn(Optional.of(existingEntry));

        LedgerEntryCreateRequest request = new LedgerEntryCreateRequest(
                10L,
                LedgerEntryType.PAYMENT_RECEIVED,
                new BigDecimal("300.00"),
                "UPI Payment",
                LocalDateTime.now(),
                "IDEM-PAY-99"
        );

        LedgerEntryResponse response = ledgerService.createLedgerEntry(request);

        assertNotNull(response);
        assertEquals(105L, response.getId());
        verify(ledgerEntryRepository, never()).save(any(LedgerEntry.class));
    }

    @Test
    @DisplayName("Should prevent transaction on archived customer")
    void testRejectTransactionOnArchivedCustomer() {
        sampleCustomer.setArchived(true);
        sampleCustomer.setArchivedAt(Instant.now());

        when(securityUtils.getCurrentUser()).thenReturn(sampleUser);
        when(customerRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(sampleCustomer));

        LedgerEntryCreateRequest request = new LedgerEntryCreateRequest(
                10L,
                LedgerEntryType.CREDIT_GIVEN,
                new BigDecimal("200.00"),
                "Archived customer credit attempt",
                LocalDateTime.now(),
                "TXN-ARCHIVED-1"
        );

        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> ledgerService.createLedgerEntry(request));
        assertTrue(ex.getMessage().contains("Cannot record new transactions for an archived customer"));
        verify(ledgerEntryRepository, never()).save(any(LedgerEntry.class));
    }
}
