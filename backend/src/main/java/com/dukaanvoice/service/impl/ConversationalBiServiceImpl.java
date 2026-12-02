package com.dukaanvoice.service.impl;

import com.dukaanvoice.config.BusinessTimeConfig;
import com.dukaanvoice.dto.voice.*;
import com.dukaanvoice.entity.Customer;
import com.dukaanvoice.entity.LedgerEntry;
import com.dukaanvoice.entity.LedgerEntryType;
import com.dukaanvoice.repository.*;
import com.dukaanvoice.service.ConversationalBiService;
import com.dukaanvoice.service.util.DevanagariTransliterator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service implementing authoritative conversational business intelligence queries.
 * Gathers data strictly from MySQL via JPA repositories with tenant isolation (userId)
 * and generates bilingual spoken responses and visual card payloads.
 */
@Service
@Transactional(readOnly = true)
public class ConversationalBiServiceImpl implements ConversationalBiService {

    private static final Logger log = LoggerFactory.getLogger(ConversationalBiServiceImpl.class);

    private final LedgerEntryRepository ledgerEntryRepository;
    private final ExpenseRepository expenseRepository;
    private final CustomerRepository customerRepository;
    private final Clock businessClock;

    public ConversationalBiServiceImpl(
            LedgerEntryRepository ledgerEntryRepository,
            ExpenseRepository expenseRepository,
            CustomerRepository customerRepository,
            String configuredTimezone) {
        this(ledgerEntryRepository, expenseRepository, customerRepository,
                Clock.system(BusinessTimeConfig.resolveZoneId(configuredTimezone)));
    }

    @Autowired
    public ConversationalBiServiceImpl(
            LedgerEntryRepository ledgerEntryRepository,
            ExpenseRepository expenseRepository,
            CustomerRepository customerRepository,
            Clock businessClock) {
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.expenseRepository = expenseRepository;
        this.customerRepository = customerRepository;
        this.businessClock = businessClock != null
                ? businessClock
                : Clock.system(ZoneId.of(BusinessTimeConfig.DEFAULT_BUSINESS_TIMEZONE));
    }

    @Override
    public VoiceInterpretResponse processBiQuery(Long userId, VoiceIntent intent, String customerName, String language, String rawTranscript) {
        ZoneId zoneId = businessClock.getZone();
        LocalDate today = LocalDate.now(businessClock);
        Instant startOfDay = BusinessTimeConfig.startOfBusinessDay(today, zoneId);
        Instant endOfDayExclusive = BusinessTimeConfig.endOfBusinessDayExclusive(today, zoneId);
        boolean isHindi = isHindi(language);

        VoiceInterpretResponse response = new VoiceInterpretResponse();
        response.setRawTranscript(rawTranscript);
        response.setIntent(intent);
        response.setRequiresConfirmation(false); // Strictly read-only; no transaction creation
        response.setConversationalBi(true);

        switch (intent) {
            case TODAY_CREDIT_SUMMARY:
                return handleTodayCreditSummary(userId, today, startOfDay, endOfDayExclusive, isHindi, response);

            case TODAY_PAYMENT_SUMMARY:
                return handleTodayPaymentSummary(userId, today, startOfDay, endOfDayExclusive, isHindi, response);

            case TODAY_EXPENSE_SUMMARY:
                return handleTodayExpenseSummary(userId, today, isHindi, response);

            case DAILY_BUSINESS_SUMMARY:
                return handleDailyBusinessSummary(userId, today, startOfDay, endOfDayExclusive, isHindi, response);

            case CUSTOMER_BALANCE:
                return handleCustomerBalance(userId, customerName, isHindi, response);

            case TOP_OUTSTANDING_CUSTOMERS:
                return handleTopOutstandingCustomers(userId, isHindi, response);

            case RECENT_TRANSACTIONS:
                return handleRecentTransactions(userId, isHindi, response);

            default:
                response.setStatus(VoiceStatus.UNSUPPORTED_INTENT);
                String msg = isHindi
                        ? "इस व्यावसायिक प्रश्न को समझने में असमर्थ। आप पूछ सकते हैं: 'आज कितना उधार दिया?', 'आज का पूरा हिसाब', 'सबसे ज्यादा उधारी किसकी है?'"
                        : "Could not understand this business intelligence query. You can ask: 'Today credit given', 'Today business summary', 'Top debtors'.";
                response.setMessage(msg);
                return response;
        }
    }

    /**
     * Today's Credit Given Summary
     */
    private VoiceInterpretResponse handleTodayCreditSummary(Long userId, LocalDate today, Instant startOfDay, Instant endOfDayExclusive, boolean isHindi, VoiceInterpretResponse response) {
        BigDecimal creditSum = safeBigDecimal(ledgerEntryRepository.sumAmountByUserIdAndEntryTypeAndDateBetween(
                userId, LedgerEntryType.CREDIT_GIVEN, startOfDay, endOfDayExclusive
        ));

        long txCount = ledgerEntryRepository.countByUserIdAndEntryTypeAndDateBetween(
                userId, LedgerEntryType.CREDIT_GIVEN, startOfDay, endOfDayExclusive
        );

        long customerCount = ledgerEntryRepository.countDistinctCustomersByUserIdAndEntryTypeAndDateBetween(
                userId, LedgerEntryType.CREDIT_GIVEN, startOfDay, endOfDayExclusive
        );

        ConversationalSummaryDto summary = new ConversationalSummaryDto();
        summary.setIntentType(VoiceIntent.TODAY_CREDIT_SUMMARY.name());
        summary.setTitle("Today's Credit Given");
        summary.setTitleHindi("आज का दिया गया उधार");
        summary.setTargetDate(today);
        summary.setPrimaryAmount(creditSum);
        summary.setFormattedPrimaryAmount("₹" + formatInr(creditSum));

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("Credit Given", "₹" + formatInr(creditSum));
        metrics.put("Customers Count", customerCount);
        metrics.put("Transactions Count", txCount);
        summary.setMetrics(metrics);

        String spoken;
        String display;
        if (creditSum.compareTo(BigDecimal.ZERO) == 0 && txCount == 0) {
            spoken = isHindi
                    ? "आज आपने किसी भी ग्राहक को कोई नया उधार नहीं दिया है।"
                    : "You haven't given any credit today.";
            display = isHindi
                    ? "आज कोई नया उधार दर्ज नहीं किया गया है।"
                    : "No credit entries recorded today.";
        } else {
            spoken = isHindi
                    ? String.format("आज आपने %d ग्राहकों को कुल ₹%s का उधार दिया है।", customerCount, formatInr(creditSum))
                    : String.format("Today you have given ₹%s in credit across %d customer%s (%d transaction%s).",
                    formatInr(creditSum), customerCount, customerCount == 1 ? "" : "s", txCount, txCount == 1 ? "" : "s");
            display = spoken;
        }

        summary.setSpokenText(spoken);
        summary.setDisplayText(display);

        response.setStatus(VoiceStatus.SUCCESS);
        response.setMessage(display);
        response.setConversationalSummary(summary);
        return response;
    }

    /**
     * Today's Payment Received Summary
     */
    private VoiceInterpretResponse handleTodayPaymentSummary(Long userId, LocalDate today, Instant startOfDay, Instant endOfDayExclusive, boolean isHindi, VoiceInterpretResponse response) {
        BigDecimal paymentSum = safeBigDecimal(ledgerEntryRepository.sumAmountByUserIdAndEntryTypeAndDateBetween(
                userId, LedgerEntryType.PAYMENT_RECEIVED, startOfDay, endOfDayExclusive
        ));

        long txCount = ledgerEntryRepository.countByUserIdAndEntryTypeAndDateBetween(
                userId, LedgerEntryType.PAYMENT_RECEIVED, startOfDay, endOfDayExclusive
        );

        long customerCount = ledgerEntryRepository.countDistinctCustomersByUserIdAndEntryTypeAndDateBetween(
                userId, LedgerEntryType.PAYMENT_RECEIVED, startOfDay, endOfDayExclusive
        );

        ConversationalSummaryDto summary = new ConversationalSummaryDto();
        summary.setIntentType(VoiceIntent.TODAY_PAYMENT_SUMMARY.name());
        summary.setTitle("Today's Payments Received");
        summary.setTitleHindi("आज की प्राप्त जमा राशि");
        summary.setTargetDate(today);
        summary.setPrimaryAmount(paymentSum);
        summary.setFormattedPrimaryAmount("₹" + formatInr(paymentSum));

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("Payments Received", "₹" + formatInr(paymentSum));
        metrics.put("Customers Count", customerCount);
        metrics.put("Transactions Count", txCount);
        summary.setMetrics(metrics);

        String spoken;
        String display;
        if (paymentSum.compareTo(BigDecimal.ZERO) == 0 && txCount == 0) {
            spoken = isHindi
                    ? "आज कोई जमा राशि या पेमेंट प्राप्त नहीं हुई है।"
                    : "No payments received today.";
            display = isHindi
                    ? "आज कोई जमा राशि दर्ज नहीं की गई है।"
                    : "No payment entries recorded today.";
        } else {
            spoken = isHindi
                    ? String.format("आज आपको %d लेन-देन में कुल ₹%s की जमा राशि मिली है।", txCount, formatInr(paymentSum))
                    : String.format("Today you have received ₹%s in payments across %d transaction%s.",
                    formatInr(paymentSum), txCount, txCount == 1 ? "" : "s");
            display = spoken;
        }

        summary.setSpokenText(spoken);
        summary.setDisplayText(display);

        response.setStatus(VoiceStatus.SUCCESS);
        response.setMessage(display);
        response.setConversationalSummary(summary);
        return response;
    }

    /**
     * Today's Shop Expense Summary
     */
    private VoiceInterpretResponse handleTodayExpenseSummary(Long userId, LocalDate today, boolean isHindi, VoiceInterpretResponse response) {
        BigDecimal expenseSum = safeBigDecimal(expenseRepository.sumAmountByUserIdAndExpenseDate(userId, today));
        long count = expenseRepository.countByUserIdAndExpenseDate(userId, today);

        ConversationalSummaryDto summary = new ConversationalSummaryDto();
        summary.setIntentType(VoiceIntent.TODAY_EXPENSE_SUMMARY.name());
        summary.setTitle("Today's Shop Expenses");
        summary.setTitleHindi("आज का दुकान खर्च");
        summary.setTargetDate(today);
        summary.setPrimaryAmount(expenseSum);
        summary.setFormattedPrimaryAmount("₹" + formatInr(expenseSum));

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("Shop Expenses", "₹" + formatInr(expenseSum));
        metrics.put("Expense Count", count);
        summary.setMetrics(metrics);

        String spoken;
        String display;
        if (expenseSum.compareTo(BigDecimal.ZERO) == 0 && count == 0) {
            spoken = isHindi
                    ? "आज दुकान का कोई खर्चा दर्ज नहीं किया गया है।"
                    : "No shop expenses recorded today.";
            display = isHindi
                    ? "आज कोई दुकान खर्च दर्ज नहीं है।"
                    : "No expense records found for today.";
        } else {
            spoken = isHindi
                    ? String.format("आज का कुल दुकान खर्च ₹%s हुआ है (%d प्रविष्टियां)।", formatInr(expenseSum), count)
                    : String.format("Today's total shop expenses are ₹%s across %d entr%s.",
                    formatInr(expenseSum), count, count == 1 ? "y" : "ies");
            display = spoken;
        }

        summary.setSpokenText(spoken);
        summary.setDisplayText(display);

        response.setStatus(VoiceStatus.SUCCESS);
        response.setMessage(display);
        response.setConversationalSummary(summary);
        return response;
    }

    /**
     * Full Daily Business Summary
     * Explicitly displays credit given, payments received, expenses, and net cash movement separately.
     * Never labels net cash movement as profit.
     */
    private VoiceInterpretResponse handleDailyBusinessSummary(Long userId, LocalDate today, Instant startOfDay, Instant endOfDayExclusive, boolean isHindi, VoiceInterpretResponse response) {
        BigDecimal creditSum = safeBigDecimal(ledgerEntryRepository.sumAmountByUserIdAndEntryTypeAndDateBetween(
                userId, LedgerEntryType.CREDIT_GIVEN, startOfDay, endOfDayExclusive
        ));

        BigDecimal paymentSum = safeBigDecimal(ledgerEntryRepository.sumAmountByUserIdAndEntryTypeAndDateBetween(
                userId, LedgerEntryType.PAYMENT_RECEIVED, startOfDay, endOfDayExclusive
        ));

        BigDecimal expenseSum = safeBigDecimal(expenseRepository.sumAmountByUserIdAndExpenseDate(userId, today));

        // Net cash movement = Payments received minus shop expenses (NOT profit!)
        BigDecimal netCashMovement = paymentSum.subtract(expenseSum).setScale(2, RoundingMode.HALF_UP);

        long activeCustomersCount = ledgerEntryRepository.countDistinctCustomersByUserIdAndDateBetween(
                userId, startOfDay, endOfDayExclusive
        );

        ConversationalSummaryDto summary = new ConversationalSummaryDto();
        summary.setIntentType(VoiceIntent.DAILY_BUSINESS_SUMMARY.name());
        summary.setTitle("Daily Business Summary");
        summary.setTitleHindi("आज का पूरा व्यावसायिक हिसाब");
        summary.setTargetDate(today);
        summary.setPrimaryAmount(netCashMovement);
        summary.setFormattedPrimaryAmount("₹" + formatInr(netCashMovement));

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("Payments Received", "₹" + formatInr(paymentSum));
        metrics.put("Credit Given", "₹" + formatInr(creditSum));
        metrics.put("Shop Expenses", "₹" + formatInr(expenseSum));
        metrics.put("Net Cash Movement", "₹" + formatInr(netCashMovement));
        metrics.put("Active Customers", activeCustomersCount);
        summary.setMetrics(metrics);

        String spoken = isHindi
                ? String.format("आज का पूरा हिसाब: कुल जमा मिली ₹%s, उधार दिया ₹%s, और दुकान खर्च ₹%s। शुद्ध कैश संचलन ₹%s है।",
                formatInr(paymentSum), formatInr(creditSum), formatInr(expenseSum), formatInr(netCashMovement))
                : String.format("Today's business summary: Payments received ₹%s, credit given ₹%s, and expenses ₹%s. Net cash movement is ₹%s.",
                formatInr(paymentSum), formatInr(creditSum), formatInr(expenseSum), formatInr(netCashMovement));

        summary.setSpokenText(spoken);
        summary.setDisplayText(spoken);

        response.setStatus(VoiceStatus.SUCCESS);
        response.setMessage(spoken);
        response.setConversationalSummary(summary);
        return response;
    }

    /**
     * Customer Balance Inquiry
     */
    private VoiceInterpretResponse handleCustomerBalance(Long userId, String customerName, boolean isHindi, VoiceInterpretResponse response) {
        if (!StringUtils.hasText(customerName)) {
            response.setStatus(VoiceStatus.MISSING_CUSTOMER);
            String msg = isHindi
                    ? "कृपया ग्राहक का नाम बताएं (जैसे: 'सुरेश का कितना बाकी है?')।"
                    : "Please specify a customer name (e.g. 'What is Suresh's balance?').";
            response.setMessage(msg);
            return response;
        }

        String cleanedName = cleanHonorifics(customerName);
        List<Customer> shopCustomers = customerRepository.findByUserIdAndArchivedFalseOrderByNameAsc(userId);
        List<Customer> matched = findMatchingCustomers(shopCustomers, cleanedName);

        if (matched.isEmpty()) {
            response.setStatus(VoiceStatus.CUSTOMER_NOT_FOUND);
            String msg = isHindi
                    ? String.format("ग्राहक '%s' आपके खाते में नहीं मिला।", cleanedName)
                    : String.format("Customer '%s' was not found in your customers list.", cleanedName);
            response.setMessage(msg);
            return response;
        }

        if (matched.size() > 1) {
            response.setStatus(VoiceStatus.AMBIGUOUS_CUSTOMER);
            response.setRequiresDisambiguation(true);
            response.setCandidateCustomers(mapToCandidates(userId, matched));
            String msg = isHindi
                    ? String.format("'%s' नाम से एक से अधिक ग्राहक मिले। कृपया सही ग्राहक चुनें।", cleanedName)
                    : String.format("Multiple customers match '%s'. Please select the intended customer.", cleanedName);
            response.setMessage(msg);
            return response;
        }

        Customer singleCustomer = matched.get(0);
        SingleCustomerBalanceProjection proj = ledgerEntryRepository.findBalanceByUserIdAndCustomerId(userId, singleCustomer.getId());

        BigDecimal totalCredit = (proj != null && proj.getTotalCredit() != null)
                ? proj.getTotalCredit().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalPayment = (proj != null && proj.getTotalPayment() != null)
                ? proj.getTotalPayment().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        BigDecimal balance = totalCredit.subtract(totalPayment).setScale(2, RoundingMode.HALF_UP);
        Long entryCount = (proj != null && proj.getEntryCount() != null) ? proj.getEntryCount() : 0L;

        ConversationalSummaryDto summary = new ConversationalSummaryDto();
        summary.setIntentType(VoiceIntent.CUSTOMER_BALANCE.name());
        summary.setTitle("Customer Balance: " + singleCustomer.getName());
        summary.setTitleHindi("ग्राहक बकाया हिसाब: " + singleCustomer.getName());
        summary.setCustomerId(singleCustomer.getId());
        summary.setCustomerName(singleCustomer.getName());
        summary.setPrimaryAmount(balance);
        summary.setFormattedPrimaryAmount("₹" + formatInr(balance));

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("Outstanding Balance", "₹" + formatInr(balance));
        metrics.put("Total Credit Given", "₹" + formatInr(totalCredit));
        metrics.put("Total Payments Received", "₹" + formatInr(totalPayment));
        metrics.put("Total Transactions", entryCount);
        summary.setMetrics(metrics);

        String spoken;
        if (balance.compareTo(BigDecimal.ZERO) > 0) {
            spoken = isHindi
                    ? String.format("%s का कुल बकाया ₹%s है। कुल उधार ₹%s और कुल जमा ₹%s है।",
                    singleCustomer.getName(), formatInr(balance), formatInr(totalCredit), formatInr(totalPayment))
                    : String.format("%s has an outstanding balance of ₹%s. Total credit is ₹%s and total payments received is ₹%s.",
                    singleCustomer.getName(), formatInr(balance), formatInr(totalCredit), formatInr(totalPayment));
        } else if (balance.compareTo(BigDecimal.ZERO) == 0) {
            spoken = isHindi
                    ? String.format("%s का हिसाब बराबर है। कोई बकाया नहीं है।", singleCustomer.getName())
                    : String.format("%s's account is fully settled. Outstanding balance is zero.", singleCustomer.getName());
        } else {
            BigDecimal advance = balance.abs();
            spoken = isHindi
                    ? String.format("%s का ₹%s एडवांस जमा है।", singleCustomer.getName(), formatInr(advance))
                    : String.format("%s has an advance deposit of ₹%s.", singleCustomer.getName(), formatInr(advance));
        }

        summary.setSpokenText(spoken);
        summary.setDisplayText(spoken);

        response.setStatus(VoiceStatus.SUCCESS);
        response.setMessage(spoken);
        response.setConversationalSummary(summary);
        return response;
    }

    /**
     * Top Outstanding Customers
     * Strict privacy: Only exposes customer name and outstanding amount (NO phone numbers).
     */
    private VoiceInterpretResponse handleTopOutstandingCustomers(Long userId, boolean isHindi, VoiceInterpretResponse response) {
        List<Customer> customerList = customerRepository.findByUserIdAndArchivedFalseOrderByNameAsc(userId);
        Map<Long, Customer> customerMap = customerList.stream()
                .collect(Collectors.toMap(Customer::getId, c -> c, (c1, c2) -> c1));

        List<CustomerBalanceProjection> balances = ledgerEntryRepository.findCustomerBalancesByUserId(userId);

        List<Map<String, Object>> debtorList = new ArrayList<>();
        BigDecimal totalReceivable = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        for (CustomerBalanceProjection b : balances) {
            BigDecimal credit = b.getTotalCredit() != null ? b.getTotalCredit() : BigDecimal.ZERO;
            BigDecimal payment = b.getTotalPayment() != null ? b.getTotalPayment() : BigDecimal.ZERO;
            BigDecimal balance = credit.subtract(payment).setScale(2, RoundingMode.HALF_UP);

            if (balance.compareTo(BigDecimal.ZERO) > 0) {
                Customer customer = customerMap.get(b.getCustomerId());
                if (customer == null) continue;

                totalReceivable = totalReceivable.add(balance);

                Map<String, Object> debtorItem = new LinkedHashMap<>();
                debtorItem.put("customerId", customer.getId());
                debtorItem.put("customerName", customer.getName());
                debtorItem.put("outstandingBalance", balance);
                debtorItem.put("formattedOutstandingBalance", "₹" + formatInr(balance));
                debtorItem.put("lastTransaction", b.getLastTransaction());
                // Notice: Phone number is explicitly omitted for customer privacy
                debtorList.add(debtorItem);
            }
        }

        // Sort descending by highest outstanding balance
        debtorList.sort((d1, d2) -> {
            BigDecimal b1 = (BigDecimal) d1.get("outstandingBalance");
            BigDecimal b2 = (BigDecimal) d2.get("outstandingBalance");
            return b2.compareTo(b1);
        });

        List<Map<String, Object>> topDebtors = debtorList.stream().limit(5).collect(Collectors.toList());

        ConversationalSummaryDto summary = new ConversationalSummaryDto();
        summary.setIntentType(VoiceIntent.TOP_OUTSTANDING_CUSTOMERS.name());
        summary.setTitle("Top Outstanding Customers");
        summary.setTitleHindi("शीर्ष बकायेदार ग्राहक");
        summary.setPrimaryAmount(totalReceivable);
        summary.setFormattedPrimaryAmount("₹" + formatInr(totalReceivable));
        summary.setItems(topDebtors);

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("Total Market Dues", "₹" + formatInr(totalReceivable));
        metrics.put("Customers with Dues", debtorList.size());
        summary.setMetrics(metrics);

        String spoken;
        String display;
        if (topDebtors.isEmpty()) {
            spoken = isHindi
                    ? "आपके पास किसी ग्राहक का कोई बकाया उधार नहीं है। सभी खाते साफ हैं।"
                    : "You currently have no customers with outstanding dues. All accounts are settled.";
            display = spoken;
        } else {
            String topCustomerName = (String) topDebtors.get(0).get("customerName");
            BigDecimal topBalance = (BigDecimal) topDebtors.get(0).get("outstandingBalance");

            spoken = isHindi
                    ? String.format("सबसे ज्यादा बकाया %s का ₹%s है। कुल %d ग्राहकों से ₹%s लेने बाकी हैं।",
                    topCustomerName, formatInr(topBalance), debtorList.size(), formatInr(totalReceivable))
                    : String.format("The top outstanding balance is %s with ₹%s. Total receivable across %d customers is ₹%s.",
                    topCustomerName, formatInr(topBalance), debtorList.size(), formatInr(totalReceivable));

            display = spoken;
        }

        summary.setSpokenText(spoken);
        summary.setDisplayText(display);

        response.setStatus(VoiceStatus.SUCCESS);
        response.setMessage(display);
        response.setConversationalSummary(summary);
        return response;
    }

    /**
     * Recent Transactions
     */
    private VoiceInterpretResponse handleRecentTransactions(Long userId, boolean isHindi, VoiceInterpretResponse response) {
        List<LedgerEntry> entries = ledgerEntryRepository.findTop10ByUserIdOrderByTransactionDateDesc(userId);

        List<Map<String, Object>> items = new ArrayList<>();
        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd MMM, hh:mm a", Locale.ENGLISH)
                .withZone(businessClock.getZone());

        for (LedgerEntry entry : entries) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", entry.getId());
            item.put("customerId", entry.getCustomer().getId());
            item.put("customerName", entry.getCustomer().getName());
            item.put("entryType", entry.getEntryType().name());
            item.put("entryTypeDisplay", entry.getEntryType() == LedgerEntryType.CREDIT_GIVEN ? "Credit (उधार)" : "Payment (जमा)");
            item.put("amount", entry.getAmount());
            item.put("formattedAmount", "₹" + formatInr(entry.getAmount()));
            item.put("transactionDate", entry.getTransactionDate() != null ? dtf.format(entry.getTransactionDate()) : "");
            item.put("notes", entry.getNotes() != null ? entry.getNotes() : "");
            items.add(item);
        }

        ConversationalSummaryDto summary = new ConversationalSummaryDto();
        summary.setIntentType(VoiceIntent.RECENT_TRANSACTIONS.name());
        summary.setTitle("Recent Transactions");
        summary.setTitleHindi("हाल के लेन-देन");
        summary.setItems(items);

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("Total Retrieved", items.size());
        summary.setMetrics(metrics);

        String spoken;
        String display;
        if (items.isEmpty()) {
            spoken = isHindi
                    ? "हाल ही में कोई लेन-देन दर्ज नहीं किया गया है।"
                    : "No recent transactions found.";
            display = spoken;
        } else {
            spoken = isHindi
                    ? String.format("आपके हाल के %d लेन-देन स्क्रीन पर दिखाए गए हैं।", items.size())
                    : String.format("Showing your latest %d transactions on screen.", items.size());
            display = spoken;
        }

        summary.setSpokenText(spoken);
        summary.setDisplayText(display);

        response.setStatus(VoiceStatus.SUCCESS);
        response.setMessage(display);
        response.setConversationalSummary(summary);
        return response;
    }

    private BigDecimal safeBigDecimal(BigDecimal value) {
        return value != null ? value.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private boolean isHindi(String language) {
        if (language == null) return true;
        String l = language.trim().toLowerCase();
        return l.startsWith("hi");
    }

    private String formatInr(BigDecimal amount) {
        if (amount == null) return "0.00";
        return String.format(Locale.US, "%,.2f", amount);
    }

    private String cleanHonorifics(String name) {
        if (name == null) return "";
        return name
                .replaceAll("(?i)\\b(ji|bhai|bhaiya|uncle|sahab|sahib|behan|seth|sethji)\\b", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private List<Customer> findMatchingCustomers(List<Customer> shopCustomers, String search) {
        if (search == null || search.isBlank()) {
            return Collections.emptyList();
        }
        String cleanQuery = search.trim().toLowerCase();
        String transliteratedQuery = DevanagariTransliterator.toLatin(cleanQuery).toLowerCase();

        // 1. Exact match
        List<Customer> exactMatches = shopCustomers.stream()
                .filter(c -> c.getName().trim().equalsIgnoreCase(search.trim())
                        || c.getName().trim().equalsIgnoreCase(transliteratedQuery))
                .collect(Collectors.toList());
        if (!exactMatches.isEmpty()) {
            return exactMatches;
        }

        // 2. Case-insensitive transliterated match
        return shopCustomers.stream()
                .filter(c -> {
                    String cNameLower = c.getName().toLowerCase();
                    String cTrans = DevanagariTransliterator.toLatin(cNameLower).toLowerCase();
                    return cNameLower.contains(cleanQuery)
                            || cTrans.contains(cleanQuery)
                            || cNameLower.contains(transliteratedQuery)
                            || cTrans.contains(transliteratedQuery);
                })
                .collect(Collectors.toList());
    }

    private List<VoiceCustomerCandidateDto> mapToCandidates(Long userId, List<Customer> customers) {
        return customers.stream()
                .map(c -> {
                    SingleCustomerBalanceProjection proj = ledgerEntryRepository.findBalanceByUserIdAndCustomerId(userId, c.getId());
                    BigDecimal credit = (proj != null && proj.getTotalCredit() != null) ? proj.getTotalCredit() : BigDecimal.ZERO;
                    BigDecimal payment = (proj != null && proj.getTotalPayment() != null) ? proj.getTotalPayment() : BigDecimal.ZERO;
                    BigDecimal balance = credit.subtract(payment).setScale(2, RoundingMode.HALF_UP);
                    return new VoiceCustomerCandidateDto(
                            c.getId(),
                            c.getName(),
                            c.getPhoneNumber(),
                            balance
                    );
                })
                .collect(Collectors.toList());
    }
}
