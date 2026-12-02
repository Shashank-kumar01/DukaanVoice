package com.dukaanvoice.dto;

import com.dukaanvoice.entity.PaymentMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public class ExpenseResponse {

    private Long id;
    private Long categoryId;
    private String categoryName;
    private BigDecimal amount;
    private String description;
    private PaymentMode paymentMode;
    private LocalDate expenseDate;
    private String idempotencyKey;
    private Instant createdAt;

    public ExpenseResponse() {
    }

    public ExpenseResponse(Long id, Long categoryId, String categoryName, BigDecimal amount,
                           String description, PaymentMode paymentMode, LocalDate expenseDate,
                           Instant createdAt) {
        this(id, categoryId, categoryName, amount, description, paymentMode, expenseDate, null, createdAt);
    }

    public ExpenseResponse(Long id, Long categoryId, String categoryName, BigDecimal amount,
                           String description, PaymentMode paymentMode, LocalDate expenseDate,
                           String idempotencyKey, Instant createdAt) {
        this.id = id;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.amount = amount;
        this.description = description;
        this.paymentMode = paymentMode;
        this.expenseDate = expenseDate;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public PaymentMode getPaymentMode() {
        return paymentMode;
    }

    public void setPaymentMode(PaymentMode paymentMode) {
        this.paymentMode = paymentMode;
    }

    public LocalDate getExpenseDate() {
        return expenseDate;
    }

    public void setExpenseDate(LocalDate expenseDate) {
        this.expenseDate = expenseDate;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
