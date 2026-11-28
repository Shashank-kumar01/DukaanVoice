package com.dukaanvoice.service;

import com.dukaanvoice.dto.ExpenseCreateRequest;
import com.dukaanvoice.dto.ExpenseResponse;
import com.dukaanvoice.entity.Category;
import com.dukaanvoice.entity.Expense;
import com.dukaanvoice.entity.PaymentMode;
import com.dukaanvoice.entity.User;
import com.dukaanvoice.exception.InvalidTransactionException;
import com.dukaanvoice.exception.ResourceNotFoundException;
import com.dukaanvoice.repository.CategoryRepository;
import com.dukaanvoice.repository.ExpenseRepository;
import com.dukaanvoice.security.SecurityUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private SecurityUtils securityUtils;

    @InjectMocks
    private ExpenseServiceImpl expenseService;

    private User sampleUser;
    private Category sampleCategory;

    @BeforeEach
    void setUp() {
        sampleUser = new User("shop@example.com", "pass", "Ramesh Kumar", "Ramesh Kirana", "9876543210", "hi");
        sampleUser.setId(1L);

        sampleCategory = new Category(sampleUser, "Utilities", "Electricity and water bills");
        sampleCategory.setId(10L);
    }

    @Test
    @DisplayName("Should successfully create expense with idempotency key")
    void testCreateExpense() {
        when(securityUtils.getCurrentUser()).thenReturn(sampleUser);
        when(categoryRepository.findById(10L)).thenReturn(Optional.of(sampleCategory));

        Expense savedExpense = new Expense(
                sampleUser,
                sampleCategory,
                new BigDecimal("450.00"),
                "Electricity Bill",
                PaymentMode.UPI,
                LocalDate.now(),
                "EXP-TEST-123"
        );
        savedExpense.setId(50L);

        when(expenseRepository.findByUserIdAndIdempotencyKey(1L, "EXP-TEST-123")).thenReturn(Optional.empty());
        when(expenseRepository.save(any(Expense.class))).thenReturn(savedExpense);

        ExpenseCreateRequest request = new ExpenseCreateRequest(
                10L,
                new BigDecimal("450.00"),
                "Electricity Bill",
                PaymentMode.UPI,
                LocalDate.now(),
                "EXP-TEST-123"
        );

        ExpenseResponse response = expenseService.createExpense(request);

        assertNotNull(response);
        assertEquals(50L, response.getId());
        assertEquals(new BigDecimal("450.00"), response.getAmount());
        assertEquals("EXP-TEST-123", response.getIdempotencyKey());
        verify(expenseRepository, times(1)).save(any(Expense.class));
    }

    @Test
    @DisplayName("Should return existing expense on duplicate idempotency key without re-saving")
    void testExpenseIdempotencyDeduplication() {
        when(securityUtils.getCurrentUser()).thenReturn(sampleUser);
        when(categoryRepository.findById(10L)).thenReturn(Optional.of(sampleCategory));

        Expense existing = new Expense(
                sampleUser,
                sampleCategory,
                new BigDecimal("450.00"),
                "Electricity Bill",
                PaymentMode.UPI,
                LocalDate.now(),
                "EXP-TEST-123"
        );
        existing.setId(50L);

        when(expenseRepository.findByUserIdAndIdempotencyKey(1L, "EXP-TEST-123")).thenReturn(Optional.of(existing));

        ExpenseCreateRequest request = new ExpenseCreateRequest(
                10L,
                new BigDecimal("450.00"),
                "Electricity Bill",
                PaymentMode.UPI,
                LocalDate.now(),
                "EXP-TEST-123"
        );

        ExpenseResponse response = expenseService.createExpense(request);

        assertNotNull(response);
        assertEquals(50L, response.getId());
        verify(expenseRepository, never()).save(any(Expense.class));
    }

    @Test
    @DisplayName("Should reject zero or negative expense amounts")
    void testRejectZeroOrNegativeExpense() {
        when(securityUtils.getCurrentUser()).thenReturn(sampleUser);

        ExpenseCreateRequest zeroReq = new ExpenseCreateRequest(
                10L,
                BigDecimal.ZERO,
                "Zero expense",
                PaymentMode.CASH,
                LocalDate.now(),
                null
        );

        assertThrows(InvalidTransactionException.class, () -> expenseService.createExpense(zeroReq));
    }

    @Test
    @DisplayName("Should reject expense for category belonging to another user")
    void testCategoryTenantIsolation() {
        when(securityUtils.getCurrentUser()).thenReturn(sampleUser);

        User otherUser = new User("other@example.com", "pass", "Other Shop", "Other Kirana", "9123456780", "hi");
        otherUser.setId(99L);
        Category otherCategory = new Category(otherUser, "Private Category", "Other notes");
        otherCategory.setId(99L);

        when(categoryRepository.findById(99L)).thenReturn(Optional.of(otherCategory));

        ExpenseCreateRequest request = new ExpenseCreateRequest(
                99L,
                new BigDecimal("100.00"),
                "Other category expense",
                PaymentMode.CASH,
                LocalDate.now(),
                null
        );

        assertThrows(ResourceNotFoundException.class, () -> expenseService.createExpense(request));
    }
}
