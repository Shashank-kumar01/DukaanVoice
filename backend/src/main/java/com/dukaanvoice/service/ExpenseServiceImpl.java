package com.dukaanvoice.service;

import com.dukaanvoice.config.BusinessTimeConfig;
import com.dukaanvoice.dto.CategoryCreateRequest;
import com.dukaanvoice.dto.CategoryResponse;
import com.dukaanvoice.dto.ExpenseCreateRequest;
import com.dukaanvoice.dto.ExpenseResponse;
import com.dukaanvoice.entity.Category;
import com.dukaanvoice.entity.Expense;
import com.dukaanvoice.entity.User;
import com.dukaanvoice.exception.InvalidTransactionException;
import com.dukaanvoice.exception.ResourceNotFoundException;
import com.dukaanvoice.repository.CategoryRepository;
import com.dukaanvoice.repository.ExpenseRepository;
import com.dukaanvoice.security.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class ExpenseServiceImpl implements ExpenseService {

    private static final Logger log = LoggerFactory.getLogger(ExpenseServiceImpl.class);

    private final ExpenseRepository expenseRepository;
    private final CategoryRepository categoryRepository;
    private final SecurityUtils securityUtils;
    private final Clock businessClock;

    public ExpenseServiceImpl(ExpenseRepository expenseRepository,
                              CategoryRepository categoryRepository,
                              SecurityUtils securityUtils) {
        this(expenseRepository, categoryRepository, securityUtils,
                Clock.system(ZoneId.of(BusinessTimeConfig.DEFAULT_BUSINESS_TIMEZONE)));
    }

    @Autowired
    public ExpenseServiceImpl(ExpenseRepository expenseRepository,
                              CategoryRepository categoryRepository,
                              SecurityUtils securityUtils,
                              Clock businessClock) {
        this.expenseRepository = expenseRepository;
        this.categoryRepository = categoryRepository;
        this.securityUtils = securityUtils;
        this.businessClock = businessClock != null
                ? businessClock
                : Clock.system(ZoneId.of(BusinessTimeConfig.DEFAULT_BUSINESS_TIMEZONE));
    }

    @Override
    @Transactional
    public ExpenseResponse createExpense(ExpenseCreateRequest request) {
        User currentUser = securityUtils.getCurrentUser();
        Long userId = currentUser.getId();

        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidTransactionException("Expense amount must be strictly greater than zero.");
        }

        Category category = null;
        if (request.getCategoryId() != null) {
            category = categoryRepository.findById(request.getCategoryId())
                    .filter(c -> c.getUser() == null || c.getUser().getId().equals(userId))
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found with ID: " + request.getCategoryId()));
        }

        LocalDate expDate = request.getExpenseDate() != null ? request.getExpenseDate() : LocalDate.now(businessClock);

        // Idempotency handling
        if (StringUtils.hasText(request.getIdempotencyKey())) {
            Optional<Expense> existing = expenseRepository.findByUserIdAndIdempotencyKey(userId, request.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                log.info("Duplicate expense detected with idempotency key '{}' for user {}. Returning existing record {}.",
                        request.getIdempotencyKey(), userId, existing.get().getId());
                return mapToResponse(existing.get());
            }
        }

        Expense expense = new Expense(
                currentUser,
                category,
                request.getAmount(),
                request.getDescription().trim(),
                request.getPaymentMode(),
                expDate,
                StringUtils.hasText(request.getIdempotencyKey()) ? request.getIdempotencyKey().trim() : null
        );

        Expense saved = expenseRepository.save(expense);
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExpenseResponse> getAllExpenses(LocalDate startDate, LocalDate endDate) {
        Long userId = securityUtils.getCurrentUserId();

        List<Expense> expenses;
        if (startDate != null && endDate != null) {
            expenses = expenseRepository.findByUserIdAndExpenseDateBetweenOrderByExpenseDateDesc(userId, startDate, endDate);
        } else {
            expenses = expenseRepository.findByUserIdOrderByExpenseDateDescCreatedAtDesc(userId);
        }

        return expenses.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryResponse> getAvailableCategories() {
        Long userId = securityUtils.getCurrentUserId();
        List<Category> categories = categoryRepository.findAvailableCategoriesForUser(userId);
        return categories.stream().map(this::mapCategoryToResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CategoryResponse createCategory(CategoryCreateRequest request) {
        User currentUser = securityUtils.getCurrentUser();
        Category category = new Category(currentUser, request.getName().trim(), request.getType());
        Category saved = categoryRepository.save(category);
        return mapCategoryToResponse(saved);
    }

    @Override
    @Transactional
    public void deleteExpense(Long expenseId) {
        Long userId = securityUtils.getCurrentUserId();
        Expense expense = expenseRepository.findByIdAndUserId(expenseId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found with ID: " + expenseId));
        expenseRepository.delete(expense);
    }

    private ExpenseResponse mapToResponse(Expense expense) {
        return new ExpenseResponse(
                expense.getId(),
                expense.getCategory() != null ? expense.getCategory().getId() : null,
                expense.getCategory() != null ? expense.getCategory().getName() : "General",
                expense.getAmount(),
                expense.getDescription(),
                expense.getPaymentMode(),
                expense.getExpenseDate(),
                expense.getIdempotencyKey(),
                expense.getCreatedAt()
        );
    }

    private CategoryResponse mapCategoryToResponse(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getType(),
                category.getCreatedAt()
        );
    }
}
