package com.dukaanvoice.dto;

import com.dukaanvoice.entity.LedgerEntryType;
import java.math.BigDecimal;
import java.time.Instant;

public class LedgerEntryResponse {

    private Long id;
    private Long customerId;
    private String customerName;
    private LedgerEntryType entryType;
    private BigDecimal amount;
    private String notes;
    private Instant transactionDate;
    private String idempotencyKey;
    private Instant createdAt;

    public LedgerEntryResponse() {
    }

    public LedgerEntryResponse(Long id, Long customerId, String customerName, LedgerEntryType entryType,
                               BigDecimal amount, String notes, Instant transactionDate,
                               String idempotencyKey, Instant createdAt) {
        this.id = id;
        this.customerId = customerId;
        this.customerName = customerName;
        this.entryType = entryType;
        this.amount = amount;
        this.notes = notes;
        this.transactionDate = transactionDate;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public LedgerEntryType getEntryType() {
        return entryType;
    }

    public void setEntryType(LedgerEntryType entryType) {
        this.entryType = entryType;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Instant getTransactionDate() {
        return transactionDate;
    }

    public void setTransactionDate(Instant transactionDate) {
        this.transactionDate = transactionDate;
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
