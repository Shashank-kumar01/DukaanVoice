package com.dukaanvoice.service;

import com.dukaanvoice.dto.CategoryCreateRequest;
import com.dukaanvoice.dto.CategoryResponse;
import com.dukaanvoice.dto.ExpenseCreateRequest;
import com.dukaanvoice.dto.ExpenseResponse;

import java.time.LocalDate;
import java.util.List;

public interface ExpenseService {
    ExpenseResponse createExpense(ExpenseCreateRequest request);
    List<ExpenseResponse> getAllExpenses(LocalDate startDate, LocalDate endDate);
    List<CategoryResponse> getAvailableCategories();
    CategoryResponse createCategory(CategoryCreateRequest request);
    void deleteExpense(Long expenseId);
}
