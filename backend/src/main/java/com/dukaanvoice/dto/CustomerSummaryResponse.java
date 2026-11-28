package com.dukaanvoice.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class CustomerSummaryResponse {

    private Long id;
    private String name;
    private String phoneNumber;
    private String address;
    private String notes;
    private BigDecimal outstandingBalance;
    private BigDecimal totalCreditGiven;
    private BigDecimal totalPaymentReceived;
    private long transactionCount;
    private LocalDateTime lastTransactionDate;
    private boolean archived;
    private LocalDateTime createdAt;

    public CustomerSummaryResponse() {
    }

    public CustomerSummaryResponse(Long id, String name, String phoneNumber, String address, String notes,
                                   BigDecimal outstandingBalance, BigDecimal totalCreditGiven,
                                   BigDecimal totalPaymentReceived, long transactionCount,
                                   LocalDateTime lastTransactionDate, LocalDateTime createdAt) {
        this(id, name, phoneNumber, address, notes, outstandingBalance, totalCreditGiven, totalPaymentReceived,
                transactionCount, lastTransactionDate, false, createdAt);
    }

    public CustomerSummaryResponse(Long id, String name, String phoneNumber, String address, String notes,
                                   BigDecimal outstandingBalance, BigDecimal totalCreditGiven,
                                   BigDecimal totalPaymentReceived, long transactionCount,
                                   LocalDateTime lastTransactionDate, boolean archived, LocalDateTime createdAt) {
        this.id = id;
        this.name = name;
        this.phoneNumber = phoneNumber;
        this.address = address;
        this.notes = notes;
        this.outstandingBalance = outstandingBalance;
        this.totalCreditGiven = totalCreditGiven;
        this.totalPaymentReceived = totalPaymentReceived;
        this.transactionCount = transactionCount;
        this.lastTransactionDate = lastTransactionDate;
        this.archived = archived;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public BigDecimal getOutstandingBalance() {
        return outstandingBalance;
    }

    public void setOutstandingBalance(BigDecimal outstandingBalance) {
        this.outstandingBalance = outstandingBalance;
    }

    public BigDecimal getTotalCreditGiven() {
        return totalCreditGiven;
    }

    public void setTotalCreditGiven(BigDecimal totalCreditGiven) {
        this.totalCreditGiven = totalCreditGiven;
    }

    public BigDecimal getTotalPaymentReceived() {
        return totalPaymentReceived;
    }

    public void setTotalPaymentReceived(BigDecimal totalPaymentReceived) {
        this.totalPaymentReceived = totalPaymentReceived;
    }

    public long getTransactionCount() {
        return transactionCount;
    }

    public void setTransactionCount(long transactionCount) {
        this.transactionCount = transactionCount;
    }

    public LocalDateTime getLastTransactionDate() {
        return lastTransactionDate;
    }

    public void setLastTransactionDate(LocalDateTime lastTransactionDate) {
        this.lastTransactionDate = lastTransactionDate;
    }

    public boolean isArchived() {
        return archived;
    }

    public void setArchived(boolean archived) {
        this.archived = archived;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
