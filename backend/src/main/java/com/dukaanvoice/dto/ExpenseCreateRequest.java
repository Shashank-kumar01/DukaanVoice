package com.dukaanvoice.dto;

import com.dukaanvoice.entity.PaymentMode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public class ExpenseCreateRequest {

    private Long categoryId;

    @NotNull(message = "Expense amount is required")
    @DecimalMin(value = "0.01", message = "Expense amount must be greater than 0")
    private BigDecimal amount;

    @NotBlank(message = "Description is required")
    @Size(max = 255, message = "Description cannot exceed 255 characters")
    private String description;

    private PaymentMode paymentMode = PaymentMode.CASH;

    private LocalDate expenseDate;

    @Size(max = 64, message = "Idempotency key cannot exceed 64 characters")
    private String idempotencyKey;

    public ExpenseCreateRequest() {
    }

    public ExpenseCreateRequest(Long categoryId, BigDecimal amount, String description, PaymentMode paymentMode, LocalDate expenseDate) {
        this(categoryId, amount, description, paymentMode, expenseDate, null);
    }

    public ExpenseCreateRequest(Long categoryId, BigDecimal amount, String description, PaymentMode paymentMode, LocalDate expenseDate, String idempotencyKey) {
        this.categoryId = categoryId;
        this.amount = amount;
        this.description = description;
        this.paymentMode = paymentMode != null ? paymentMode : PaymentMode.CASH;
        this.expenseDate = expenseDate;
        this.idempotencyKey = idempotencyKey;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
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
}
