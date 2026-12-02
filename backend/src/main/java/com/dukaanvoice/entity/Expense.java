package com.dukaanvoice.entity;

import com.dukaanvoice.config.BusinessTimeConfig;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

@Entity
@Table(name = "expenses", indexes = {
    @Index(name = "idx_expenses_user_date", columnList = "user_id, expense_date"),
    @Index(name = "idx_expenses_user_category", columnList = "user_id, category_id")
}, uniqueConstraints = {
    @UniqueConstraint(name = "uq_expenses_user_idempotency", columnNames = {"user_id", "idempotency_key"})
})
public class Expense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 255)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_mode", nullable = false, length = 30)
    private PaymentMode paymentMode = PaymentMode.CASH;

    @Column(name = "expense_date", nullable = false)
    private LocalDate expenseDate;

    @Column(name = "idempotency_key", length = 64)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Expense() {
    }

    public Expense(User user, Category category, BigDecimal amount, String description, PaymentMode paymentMode, LocalDate expenseDate) {
        this(user, category, amount, description, paymentMode, expenseDate, null);
    }

    public Expense(User user, Category category, BigDecimal amount, String description, PaymentMode paymentMode, LocalDate expenseDate, String idempotencyKey) {
        this.user = user;
        this.category = category;
        this.amount = amount;
        this.description = description;
        this.paymentMode = paymentMode != null ? paymentMode : PaymentMode.CASH;
        this.expenseDate = expenseDate != null ? expenseDate : LocalDate.now(ZoneId.of(BusinessTimeConfig.DEFAULT_BUSINESS_TIMEZONE));
        this.idempotencyKey = idempotencyKey;
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.expenseDate == null) {
            this.expenseDate = LocalDate.now(ZoneId.of(BusinessTimeConfig.DEFAULT_BUSINESS_TIMEZONE));
        }
        if (this.paymentMode == null) {
            this.paymentMode = PaymentMode.CASH;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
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

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
