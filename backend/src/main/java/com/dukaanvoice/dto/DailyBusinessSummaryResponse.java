package com.dukaanvoice.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public class DailyBusinessSummaryResponse {

    private LocalDate date;
    private BigDecimal creditGiven;
    private long creditGivenCount;
    private BigDecimal paymentReceived;
    private long paymentReceivedCount;
    private BigDecimal expenses;
    private long expensesCount;
    private BigDecimal netCashflow;
    private long activeCustomersCount;

    public DailyBusinessSummaryResponse() {
    }

    public DailyBusinessSummaryResponse(LocalDate date, BigDecimal creditGiven, long creditGivenCount,
                                        BigDecimal paymentReceived, long paymentReceivedCount,
                                        BigDecimal expenses, long expensesCount,
                                        BigDecimal netCashflow, long activeCustomersCount) {
        this.date = date;
        this.creditGiven = creditGiven;
        this.creditGivenCount = creditGivenCount;
        this.paymentReceived = paymentReceived;
        this.paymentReceivedCount = paymentReceivedCount;
        this.expenses = expenses;
        this.expensesCount = expensesCount;
        this.netCashflow = netCashflow;
        this.activeCustomersCount = activeCustomersCount;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public BigDecimal getCreditGiven() {
        return creditGiven;
    }

    public void setCreditGiven(BigDecimal creditGiven) {
        this.creditGiven = creditGiven;
    }

    public long getCreditGivenCount() {
        return creditGivenCount;
    }

    public void setCreditGivenCount(long creditGivenCount) {
        this.creditGivenCount = creditGivenCount;
    }

    public BigDecimal getPaymentReceived() {
        return paymentReceived;
    }

    public void setPaymentReceived(BigDecimal paymentReceived) {
        this.paymentReceived = paymentReceived;
    }

    public long getPaymentReceivedCount() {
        return paymentReceivedCount;
    }

    public void setPaymentReceivedCount(long paymentReceivedCount) {
        this.paymentReceivedCount = paymentReceivedCount;
    }

    public BigDecimal getExpenses() {
        return expenses;
    }

    public void setExpenses(BigDecimal expenses) {
        this.expenses = expenses;
    }

    public long getExpensesCount() {
        return expensesCount;
    }

    public void setExpensesCount(long expensesCount) {
        this.expensesCount = expensesCount;
    }

    public BigDecimal getNetCashflow() {
        return netCashflow;
    }

    public void setNetCashflow(BigDecimal netCashflow) {
        this.netCashflow = netCashflow;
    }

    public long getActiveCustomersCount() {
        return activeCustomersCount;
    }

    public void setActiveCustomersCount(long activeCustomersCount) {
        this.activeCustomersCount = activeCustomersCount;
    }
}
