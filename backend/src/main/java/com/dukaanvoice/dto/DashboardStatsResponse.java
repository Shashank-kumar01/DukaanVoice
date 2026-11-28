package com.dukaanvoice.dto;

import java.math.BigDecimal;
import java.util.List;

public class DashboardStatsResponse {

    private BigDecimal totalReceivable;
    private BigDecimal totalPayable;
    private long totalCustomers;
    private long customersWithDuesCount;
    private BigDecimal todayCreditGiven;
    private BigDecimal todayPaymentReceived;
    private BigDecimal todayExpenses;
    private BigDecimal todayNetCashflow;
    private List<LedgerEntryResponse> recentTransactions;
    private List<CustomerSummaryResponse> topDebtors;

    public DashboardStatsResponse() {
    }

    public DashboardStatsResponse(BigDecimal totalReceivable, BigDecimal totalPayable,
                                  long totalCustomers, long customersWithDuesCount,
                                  BigDecimal todayCreditGiven, BigDecimal todayPaymentReceived,
                                  BigDecimal todayExpenses, BigDecimal todayNetCashflow,
                                  List<LedgerEntryResponse> recentTransactions,
                                  List<CustomerSummaryResponse> topDebtors) {
        this.totalReceivable = totalReceivable;
        this.totalPayable = totalPayable;
        this.totalCustomers = totalCustomers;
        this.customersWithDuesCount = customersWithDuesCount;
        this.todayCreditGiven = todayCreditGiven;
        this.todayPaymentReceived = todayPaymentReceived;
        this.todayExpenses = todayExpenses;
        this.todayNetCashflow = todayNetCashflow;
        this.recentTransactions = recentTransactions;
        this.topDebtors = topDebtors;
    }

    public BigDecimal getTotalReceivable() {
        return totalReceivable;
    }

    public void setTotalReceivable(BigDecimal totalReceivable) {
        this.totalReceivable = totalReceivable;
    }

    public BigDecimal getTotalPayable() {
        return totalPayable;
    }

    public void setTotalPayable(BigDecimal totalPayable) {
        this.totalPayable = totalPayable;
    }

    public long getTotalCustomers() {
        return totalCustomers;
    }

    public void setTotalCustomers(long totalCustomers) {
        this.totalCustomers = totalCustomers;
    }

    public long getCustomersWithDuesCount() {
        return customersWithDuesCount;
    }

    public void setCustomersWithDuesCount(long customersWithDuesCount) {
        this.customersWithDuesCount = customersWithDuesCount;
    }

    public BigDecimal getTodayCreditGiven() {
        return todayCreditGiven;
    }

    public void setTodayCreditGiven(BigDecimal todayCreditGiven) {
        this.todayCreditGiven = todayCreditGiven;
    }

    public BigDecimal getTodayPaymentReceived() {
        return todayPaymentReceived;
    }

    public void setTodayPaymentReceived(BigDecimal todayPaymentReceived) {
        this.todayPaymentReceived = todayPaymentReceived;
    }

    public BigDecimal getTodayExpenses() {
        return todayExpenses;
    }

    public void setTodayExpenses(BigDecimal todayExpenses) {
        this.todayExpenses = todayExpenses;
    }

    public BigDecimal getTodayNetCashflow() {
        return todayNetCashflow;
    }

    public void setTodayNetCashflow(BigDecimal todayNetCashflow) {
        this.todayNetCashflow = todayNetCashflow;
    }

    public List<LedgerEntryResponse> getRecentTransactions() {
        return recentTransactions;
    }

    public void setRecentTransactions(List<LedgerEntryResponse> recentTransactions) {
        this.recentTransactions = recentTransactions;
    }

    public List<CustomerSummaryResponse> getTopDebtors() {
        return topDebtors;
    }

    public void setTopDebtors(List<CustomerSummaryResponse> topDebtors) {
        this.topDebtors = topDebtors;
    }
}
