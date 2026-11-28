package com.dukaanvoice.service;

import com.dukaanvoice.dto.CustomerSummaryResponse;
import com.dukaanvoice.dto.DailyBusinessSummaryResponse;
import com.dukaanvoice.dto.DashboardStatsResponse;
import com.dukaanvoice.dto.LedgerEntryResponse;
import com.dukaanvoice.entity.Customer;
import com.dukaanvoice.entity.LedgerEntry;
import com.dukaanvoice.entity.LedgerEntryType;
import com.dukaanvoice.repository.CustomerBalanceProjection;
import com.dukaanvoice.repository.CustomerRepository;
import com.dukaanvoice.repository.ExpenseRepository;
import com.dukaanvoice.repository.LedgerEntryRepository;
import com.dukaanvoice.security.SecurityUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DashboardServiceImpl implements DashboardService {

    private final CustomerRepository customerRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final ExpenseRepository expenseRepository;
    private final SecurityUtils securityUtils;
    private final String configuredTimezone;

    public DashboardServiceImpl(CustomerRepository customerRepository,
                                LedgerEntryRepository ledgerEntryRepository,
                                ExpenseRepository expenseRepository,
                                SecurityUtils securityUtils,
                                @Value("${dukaanvoice.timezone:Asia/Kolkata}") String configuredTimezone) {
        this.customerRepository = customerRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.expenseRepository = expenseRepository;
        this.securityUtils = securityUtils;
        this.configuredTimezone = configuredTimezone;
    }

    private ZoneId getShopkeeperZoneId() {
        try {
            if (StringUtils.hasText(configuredTimezone)) {
                return ZoneId.of(configuredTimezone.trim());
            }
        } catch (Exception e) {
            // fallback
        }
        return ZoneId.of("Asia/Kolkata");
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardStatsResponse getDashboardStats() {
        Long userId = securityUtils.getCurrentUserId();

        long totalCustomers = customerRepository.countByUserIdAndArchivedFalse(userId);
        List<Customer> customerList = customerRepository.findByUserIdAndArchivedFalseOrderByNameAsc(userId);
        Map<Long, Customer> customerMap = customerList.stream()
                .collect(Collectors.toMap(Customer::getId, c -> c, (c1, c2) -> c1));

        List<CustomerBalanceProjection> balances = ledgerEntryRepository.findCustomerBalancesByUserId(userId);

        BigDecimal totalReceivable = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalPayable = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        long customersWithDuesCount = 0;

        List<CustomerSummaryResponse> debtorList = new ArrayList<>();

        for (CustomerBalanceProjection b : balances) {
            BigDecimal credit = b.getTotalCredit() != null ? b.getTotalCredit() : BigDecimal.ZERO;
            BigDecimal payment = b.getTotalPayment() != null ? b.getTotalPayment() : BigDecimal.ZERO;
            BigDecimal balance = credit.subtract(payment).setScale(2, RoundingMode.HALF_UP);

            Customer customer = customerMap.get(b.getCustomerId());
            if (customer == null) continue;

            if (balance.compareTo(BigDecimal.ZERO) > 0) {
                totalReceivable = totalReceivable.add(balance);
                customersWithDuesCount++;

                debtorList.add(new CustomerSummaryResponse(
                        customer.getId(),
                        customer.getName(),
                        customer.getPhoneNumber(),
                        customer.getAddress(),
                        customer.getNotes(),
                        balance,
                        credit.setScale(2, RoundingMode.HALF_UP),
                        payment.setScale(2, RoundingMode.HALF_UP),
                        b.getEntryCount() != null ? b.getEntryCount() : 0L,
                        b.getLastTransaction(),
                        customer.isArchived(),
                        customer.getCreatedAt()
                ));
            } else if (balance.compareTo(BigDecimal.ZERO) < 0) {
                totalPayable = totalPayable.add(balance.abs());
            }
        }

        // Sort top debtors by highest pending dues
        debtorList.sort((d1, d2) -> d2.getOutstandingBalance().compareTo(d1.getOutstandingBalance()));
        List<CustomerSummaryResponse> topDebtors = debtorList.stream().limit(5).collect(Collectors.toList());

        // Today's statistics using configured timezone
        LocalDate today = LocalDate.now(getShopkeeperZoneId());
        LocalDateTime startOfToday = today.atStartOfDay();
        LocalDateTime endOfToday = today.atTime(LocalTime.MAX);

        BigDecimal todayCreditGiven = ledgerEntryRepository.sumAmountByUserIdAndEntryTypeAndDateBetween(
                userId, LedgerEntryType.CREDIT_GIVEN, startOfToday, endOfToday
        ).setScale(2, RoundingMode.HALF_UP);

        BigDecimal todayPaymentReceived = ledgerEntryRepository.sumAmountByUserIdAndEntryTypeAndDateBetween(
                userId, LedgerEntryType.PAYMENT_RECEIVED, startOfToday, endOfToday
        ).setScale(2, RoundingMode.HALF_UP);

        BigDecimal todayExpenses = expenseRepository.sumAmountByUserIdAndExpenseDate(userId, today)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal todayNetCashflow = todayPaymentReceived.subtract(todayExpenses);

        // Recent 10 transactions
        List<LedgerEntry> recentEntries = ledgerEntryRepository.findTop10ByUserIdOrderByTransactionDateDesc(userId);
        List<LedgerEntryResponse> recentTransactions = recentEntries.stream().map(entry ->
                new LedgerEntryResponse(
                        entry.getId(),
                        entry.getCustomer().getId(),
                        entry.getCustomer().getName(),
                        entry.getEntryType(),
                        entry.getAmount(),
                        entry.getNotes(),
                        entry.getTransactionDate(),
                        entry.getIdempotencyKey(),
                        entry.getCreatedAt()
                )
        ).collect(Collectors.toList());

        return new DashboardStatsResponse(
                totalReceivable,
                totalPayable,
                totalCustomers,
                customersWithDuesCount,
                todayCreditGiven,
                todayPaymentReceived,
                todayExpenses,
                todayNetCashflow,
                recentTransactions,
                topDebtors
        );
    }

    @Override
    @Transactional(readOnly = true)
    public DailyBusinessSummaryResponse getDailyBusinessSummary(LocalDate date) {
        Long userId = securityUtils.getCurrentUserId();
        LocalDate targetDate = date != null ? date : LocalDate.now(getShopkeeperZoneId());

        LocalDateTime startOfDay = targetDate.atStartOfDay();
        LocalDateTime endOfDay = targetDate.atTime(LocalTime.MAX);

        BigDecimal creditGiven = ledgerEntryRepository.sumAmountByUserIdAndEntryTypeAndDateBetween(
                userId, LedgerEntryType.CREDIT_GIVEN, startOfDay, endOfDay
        ).setScale(2, RoundingMode.HALF_UP);

        long creditGivenCount = ledgerEntryRepository.countByUserIdAndEntryTypeAndDateBetween(
                userId, LedgerEntryType.CREDIT_GIVEN, startOfDay, endOfDay
        );

        BigDecimal paymentReceived = ledgerEntryRepository.sumAmountByUserIdAndEntryTypeAndDateBetween(
                userId, LedgerEntryType.PAYMENT_RECEIVED, startOfDay, endOfDay
        ).setScale(2, RoundingMode.HALF_UP);

        long paymentReceivedCount = ledgerEntryRepository.countByUserIdAndEntryTypeAndDateBetween(
                userId, LedgerEntryType.PAYMENT_RECEIVED, startOfDay, endOfDay
        );

        BigDecimal expenses = expenseRepository.sumAmountByUserIdAndExpenseDate(userId, targetDate)
                .setScale(2, RoundingMode.HALF_UP);

        long expensesCount = expenseRepository.countByUserIdAndExpenseDate(userId, targetDate);

        BigDecimal netCashflow = paymentReceived.subtract(expenses);

        long activeCustomersCount = ledgerEntryRepository.countDistinctCustomersByUserIdAndDateBetween(
                userId, startOfDay, endOfDay
        );

        return new DailyBusinessSummaryResponse(
                targetDate,
                creditGiven,
                creditGivenCount,
                paymentReceived,
                paymentReceivedCount,
                expenses,
                expensesCount,
                netCashflow,
                activeCustomersCount
        );
    }
}
