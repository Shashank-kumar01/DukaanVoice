package com.dukaanvoice.service;

import com.dukaanvoice.dto.voice.ConversationalSummaryDto;
import com.dukaanvoice.dto.voice.VoiceIntent;
import com.dukaanvoice.dto.voice.VoiceInterpretResponse;
import com.dukaanvoice.dto.voice.VoiceStatus;
import com.dukaanvoice.entity.Customer;
import com.dukaanvoice.entity.LedgerEntry;
import com.dukaanvoice.entity.LedgerEntryType;
import com.dukaanvoice.entity.User;
import com.dukaanvoice.repository.CustomerBalanceProjection;
import com.dukaanvoice.repository.CustomerRepository;
import com.dukaanvoice.repository.ExpenseRepository;
import com.dukaanvoice.repository.LedgerEntryRepository;
import com.dukaanvoice.repository.SingleCustomerBalanceProjection;
import com.dukaanvoice.service.impl.ConversationalBiServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConversationalBiServiceTest {

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private CustomerRepository customerRepository;

    private ConversationalBiServiceImpl biService;

    private User sampleUser;
    private Customer customer1;
    private Customer customer2;

    @BeforeEach
    void setUp() {
        biService = new ConversationalBiServiceImpl(
                ledgerEntryRepository,
                expenseRepository,
                customerRepository,
                "Asia/Kolkata"
        );

        sampleUser = new User("shopkeeper@example.com", "pass", "Ramesh Kumar", "Ramesh Kirana", "9876543210", "hi");
        sampleUser.setId(1L);

        customer1 = new Customer(sampleUser, "Suresh Gupta", "9876543211", "Delhi", null);
        customer1.setId(10L);

        customer2 = new Customer(sampleUser, "Amit Sharma", "9876543212", "Delhi", null);
        customer2.setId(20L);
    }

    @Test
    @DisplayName("Intent 1: TODAY_CREDIT_SUMMARY - with credit transactions (Hindi & English)")
    void testTodayCreditSummaryWithData() {
        when(ledgerEntryRepository.sumAmountByUserIdAndEntryTypeAndDateBetween(eq(1L), eq(LedgerEntryType.CREDIT_GIVEN), any(), any()))
                .thenReturn(new BigDecimal("1450.00"));
        when(ledgerEntryRepository.countByUserIdAndEntryTypeAndDateBetween(eq(1L), eq(LedgerEntryType.CREDIT_GIVEN), any(), any()))
                .thenReturn(4L);
        when(ledgerEntryRepository.countDistinctCustomersByUserIdAndEntryTypeAndDateBetween(eq(1L), eq(LedgerEntryType.CREDIT_GIVEN), any(), any()))
                .thenReturn(3L);

        // Hindi
        VoiceInterpretResponse hiResp = biService.processBiQuery(1L, VoiceIntent.TODAY_CREDIT_SUMMARY, null, "hi", "आज कितना उधार दिया?");
        assertEquals(VoiceStatus.SUCCESS, hiResp.getStatus());
        assertFalse(hiResp.isRequiresConfirmation());
        assertTrue(hiResp.isConversationalBi());
        assertNotNull(hiResp.getConversationalSummary());
        assertEquals("₹1,450.00", hiResp.getConversationalSummary().getFormattedPrimaryAmount());
        assertTrue(hiResp.getConversationalSummary().getSpokenText().contains("1,450"));
        assertTrue(hiResp.getConversationalSummary().getSpokenText().contains("3 ग्राहकों"));

        // English
        VoiceInterpretResponse enResp = biService.processBiQuery(1L, VoiceIntent.TODAY_CREDIT_SUMMARY, null, "en", "today credit given");
        assertTrue(enResp.getConversationalSummary().getSpokenText().contains("Today you have given ₹1,450.00 in credit across 3 customers"));
    }

    @Test
    @DisplayName("Intent 1: TODAY_CREDIT_SUMMARY - zero credit given today")
    void testTodayCreditSummaryZeroData() {
        when(ledgerEntryRepository.sumAmountByUserIdAndEntryTypeAndDateBetween(eq(1L), eq(LedgerEntryType.CREDIT_GIVEN), any(), any()))
                .thenReturn(BigDecimal.ZERO);
        when(ledgerEntryRepository.countByUserIdAndEntryTypeAndDateBetween(eq(1L), eq(LedgerEntryType.CREDIT_GIVEN), any(), any()))
                .thenReturn(0L);
        when(ledgerEntryRepository.countDistinctCustomersByUserIdAndEntryTypeAndDateBetween(eq(1L), eq(LedgerEntryType.CREDIT_GIVEN), any(), any()))
                .thenReturn(0L);

        VoiceInterpretResponse resp = biService.processBiQuery(1L, VoiceIntent.TODAY_CREDIT_SUMMARY, null, "hi", "आज कितना उधार दिया?");
        assertEquals(VoiceStatus.SUCCESS, resp.getStatus());
        assertTrue(resp.getConversationalSummary().getSpokenText().contains("कोई नया उधार नहीं दिया"));
    }

    @Test
    @DisplayName("Intent 2: TODAY_PAYMENT_SUMMARY - with payment transactions")
    void testTodayPaymentSummaryWithData() {
        when(ledgerEntryRepository.sumAmountByUserIdAndEntryTypeAndDateBetween(eq(1L), eq(LedgerEntryType.PAYMENT_RECEIVED), any(), any()))
                .thenReturn(new BigDecimal("3200.00"));
        when(ledgerEntryRepository.countByUserIdAndEntryTypeAndDateBetween(eq(1L), eq(LedgerEntryType.PAYMENT_RECEIVED), any(), any()))
                .thenReturn(5L);
        when(ledgerEntryRepository.countDistinctCustomersByUserIdAndEntryTypeAndDateBetween(eq(1L), eq(LedgerEntryType.PAYMENT_RECEIVED), any(), any()))
                .thenReturn(4L);

        VoiceInterpretResponse resp = biService.processBiQuery(1L, VoiceIntent.TODAY_PAYMENT_SUMMARY, null, "en", "today payment received");
        assertEquals(VoiceStatus.SUCCESS, resp.getStatus());
        assertEquals("₹3,200.00", resp.getConversationalSummary().getFormattedPrimaryAmount());
        assertTrue(resp.getConversationalSummary().getSpokenText().contains("received ₹3,200.00 in payments across 5 transactions"));
    }

    @Test
    @DisplayName("Intent 2: TODAY_PAYMENT_SUMMARY - zero payments received")
    void testTodayPaymentSummaryZeroData() {
        when(ledgerEntryRepository.sumAmountByUserIdAndEntryTypeAndDateBetween(eq(1L), eq(LedgerEntryType.PAYMENT_RECEIVED), any(), any()))
                .thenReturn(BigDecimal.ZERO);
        when(ledgerEntryRepository.countByUserIdAndEntryTypeAndDateBetween(eq(1L), eq(LedgerEntryType.PAYMENT_RECEIVED), any(), any()))
                .thenReturn(0L);
        when(ledgerEntryRepository.countDistinctCustomersByUserIdAndEntryTypeAndDateBetween(eq(1L), eq(LedgerEntryType.PAYMENT_RECEIVED), any(), any()))
                .thenReturn(0L);

        VoiceInterpretResponse resp = biService.processBiQuery(1L, VoiceIntent.TODAY_PAYMENT_SUMMARY, null, "hi", "आज कितने पैसे मिले?");
        assertEquals(VoiceStatus.SUCCESS, resp.getStatus());
        assertTrue(resp.getConversationalSummary().getSpokenText().contains("कोई जमा राशि या पेमेंट प्राप्त नहीं"));
    }

    @Test
    @DisplayName("Intent 3: TODAY_EXPENSE_SUMMARY - with expenses and zero expenses")
    void testTodayExpenseSummary() {
        when(expenseRepository.sumAmountByUserIdAndExpenseDate(eq(1L), any(LocalDate.class)))
                .thenReturn(new BigDecimal("450.00"));
        when(expenseRepository.countByUserIdAndExpenseDate(eq(1L), any(LocalDate.class)))
                .thenReturn(2L);

        VoiceInterpretResponse resp = biService.processBiQuery(1L, VoiceIntent.TODAY_EXPENSE_SUMMARY, null, "hi", "आज का खर्चा कितना हुआ?");
        assertEquals(VoiceStatus.SUCCESS, resp.getStatus());
        assertEquals("₹450.00", resp.getConversationalSummary().getFormattedPrimaryAmount());
        assertTrue(resp.getConversationalSummary().getSpokenText().contains("कुल दुकान खर्च ₹450.00 हुआ है"));

        // Zero expense test
        when(expenseRepository.sumAmountByUserIdAndExpenseDate(eq(1L), any(LocalDate.class)))
                .thenReturn(BigDecimal.ZERO);
        when(expenseRepository.countByUserIdAndExpenseDate(eq(1L), any(LocalDate.class)))
                .thenReturn(0L);

        VoiceInterpretResponse zeroResp = biService.processBiQuery(1L, VoiceIntent.TODAY_EXPENSE_SUMMARY, null, "en", "today shop expenses");
        assertTrue(zeroResp.getConversationalSummary().getSpokenText().contains("No shop expenses recorded today"));
    }

    @Test
    @DisplayName("Intent 4: DAILY_BUSINESS_SUMMARY - verifies separate credit, payment, expense and net cash movement (not labeled profit)")
    void testDailyBusinessSummaryCalculations() {
        when(ledgerEntryRepository.sumAmountByUserIdAndEntryTypeAndDateBetween(eq(1L), eq(LedgerEntryType.CREDIT_GIVEN), any(), any()))
                .thenReturn(new BigDecimal("1500.00"));
        when(ledgerEntryRepository.sumAmountByUserIdAndEntryTypeAndDateBetween(eq(1L), eq(LedgerEntryType.PAYMENT_RECEIVED), any(), any()))
                .thenReturn(new BigDecimal("2500.00"));
        when(expenseRepository.sumAmountByUserIdAndExpenseDate(eq(1L), any(LocalDate.class)))
                .thenReturn(new BigDecimal("600.00"));
        when(ledgerEntryRepository.countDistinctCustomersByUserIdAndDateBetween(eq(1L), any(), any()))
                .thenReturn(5L);

        VoiceInterpretResponse resp = biService.processBiQuery(1L, VoiceIntent.DAILY_BUSINESS_SUMMARY, null, "hi", "आज का पूरा हिसाब बताओ");
        assertEquals(VoiceStatus.SUCCESS, resp.getStatus());
        ConversationalSummaryDto summary = resp.getConversationalSummary();
        assertNotNull(summary);

        // Net cash movement = 2500 - 600 = 1900.00
        assertEquals(new BigDecimal("1900.00"), summary.getPrimaryAmount());
        assertEquals("₹1,900.00", summary.getFormattedPrimaryAmount());

        // Verify separate metrics displayed
        Map<String, Object> metrics = summary.getMetrics();
        assertEquals("₹2,500.00", metrics.get("Payments Received"));
        assertEquals("₹1,500.00", metrics.get("Credit Given"));
        assertEquals("₹600.00", metrics.get("Shop Expenses"));
        assertEquals("₹1,900.00", metrics.get("Net Cash Movement"));
        assertFalse(metrics.containsKey("Profit"), "Must NOT label net cash movement as profit");

        // Verify spoken output wording
        assertTrue(summary.getSpokenText().contains("शुद्ध कैश संचलन ₹1,900.00"));
        assertFalse(summary.getSpokenText().contains("मुनाफा") || summary.getSpokenText().contains("लाभ"), "Hindi speech must not label cashflow as profit");
    }

    @Test
    @DisplayName("Intent 5: CUSTOMER_BALANCE - customer found with outstanding dues > 0")
    void testCustomerBalancePositiveDues() {
        when(customerRepository.findByUserIdAndArchivedFalseOrderByNameAsc(1L)).thenReturn(List.of(customer1, customer2));

        SingleCustomerBalanceProjection projection = mock(SingleCustomerBalanceProjection.class);
        when(projection.getTotalCredit()).thenReturn(new BigDecimal("2000.00"));
        when(projection.getTotalPayment()).thenReturn(new BigDecimal("800.00"));
        when(projection.getEntryCount()).thenReturn(6L);
        when(ledgerEntryRepository.findBalanceByUserIdAndCustomerId(1L, 10L)).thenReturn(projection);

        VoiceInterpretResponse resp = biService.processBiQuery(1L, VoiceIntent.CUSTOMER_BALANCE, "सुरेश", "hi", "सुरेश का कितना बाकी है?");
        assertEquals(VoiceStatus.SUCCESS, resp.getStatus());
        ConversationalSummaryDto summary = resp.getConversationalSummary();
        assertNotNull(summary);
        assertEquals(10L, summary.getCustomerId());
        assertEquals("Suresh Gupta", summary.getCustomerName());
        assertEquals(new BigDecimal("1200.00"), summary.getPrimaryAmount());
        assertTrue(summary.getSpokenText().contains("कुल बकाया ₹1,200.00 है"));
    }

    @Test
    @DisplayName("Intent 5: CUSTOMER_BALANCE - customer with zero balance (settled account)")
    void testCustomerBalanceZeroSettled() {
        when(customerRepository.findByUserIdAndArchivedFalseOrderByNameAsc(1L)).thenReturn(List.of(customer1));

        SingleCustomerBalanceProjection projection = mock(SingleCustomerBalanceProjection.class);
        when(projection.getTotalCredit()).thenReturn(new BigDecimal("500.00"));
        when(projection.getTotalPayment()).thenReturn(new BigDecimal("500.00"));
        when(projection.getEntryCount()).thenReturn(2L);
        when(ledgerEntryRepository.findBalanceByUserIdAndCustomerId(1L, 10L)).thenReturn(projection);

        VoiceInterpretResponse resp = biService.processBiQuery(1L, VoiceIntent.CUSTOMER_BALANCE, "Suresh", "en", "what is Suresh balance?");
        assertEquals(VoiceStatus.SUCCESS, resp.getStatus());
        assertEquals(BigDecimal.ZERO.setScale(2), resp.getConversationalSummary().getPrimaryAmount());
        assertTrue(resp.getConversationalSummary().getSpokenText().contains("account is fully settled. Outstanding balance is zero."));
    }

    @Test
    @DisplayName("Intent 5: CUSTOMER_BALANCE - customer not found in shopkeeper records")
    void testCustomerBalanceNotFound() {
        when(customerRepository.findByUserIdAndArchivedFalseOrderByNameAsc(1L)).thenReturn(List.of(customer1));

        VoiceInterpretResponse resp = biService.processBiQuery(1L, VoiceIntent.CUSTOMER_BALANCE, "Ramesh", "hi", "रमेश का हिसाब");
        assertEquals(VoiceStatus.CUSTOMER_NOT_FOUND, resp.getStatus());
        assertFalse(resp.isRequiresConfirmation());
    }

    @Test
    @DisplayName("Intent 6: TOP_OUTSTANDING_CUSTOMERS - verifies customer privacy (no phone numbers exposed)")
    void testTopOutstandingCustomersPrivacy() {
        when(customerRepository.findByUserIdAndArchivedFalseOrderByNameAsc(1L)).thenReturn(List.of(customer1, customer2));

        CustomerBalanceProjection b1 = mock(CustomerBalanceProjection.class);
        when(b1.getCustomerId()).thenReturn(10L);
        when(b1.getTotalCredit()).thenReturn(new BigDecimal("3500.00"));
        when(b1.getTotalPayment()).thenReturn(new BigDecimal("1000.00"));

        CustomerBalanceProjection b2 = mock(CustomerBalanceProjection.class);
        when(b2.getCustomerId()).thenReturn(20L);
        when(b2.getTotalCredit()).thenReturn(new BigDecimal("1200.00"));
        when(b2.getTotalPayment()).thenReturn(new BigDecimal("200.00"));

        when(ledgerEntryRepository.findCustomerBalancesByUserId(1L)).thenReturn(List.of(b1, b2));

        VoiceInterpretResponse resp = biService.processBiQuery(1L, VoiceIntent.TOP_OUTSTANDING_CUSTOMERS, null, "hi", "सबसे ज्यादा उधारी किसकी है?");
        assertEquals(VoiceStatus.SUCCESS, resp.getStatus());
        ConversationalSummaryDto summary = resp.getConversationalSummary();
        assertNotNull(summary);
        assertEquals(2, summary.getItems().size());

        // Suresh has 2500 pending, Amit has 1000 pending. Suresh should be #1
        Map<String, Object> top1 = summary.getItems().get(0);
        assertEquals("Suresh Gupta", top1.get("customerName"));
        assertEquals(new BigDecimal("2500.00"), top1.get("outstandingBalance"));

        // Privacy verification: Ensure phone number is explicitly NOT exposed!
        assertFalse(top1.containsKey("phoneNumber"), "Customer privacy violation: phone numbers must not be exposed in top debtors");
        assertFalse(top1.containsKey("phone"), "Customer privacy violation: phone must not be exposed in top debtors");
    }

    @Test
    @DisplayName("Intent 6: TOP_OUTSTANDING_CUSTOMERS - with zero outstanding balances across all customers")
    void testTopOutstandingCustomersEmpty() {
        when(customerRepository.findByUserIdAndArchivedFalseOrderByNameAsc(1L)).thenReturn(List.of(customer1));
        when(ledgerEntryRepository.findCustomerBalancesByUserId(1L)).thenReturn(Collections.emptyList());

        VoiceInterpretResponse resp = biService.processBiQuery(1L, VoiceIntent.TOP_OUTSTANDING_CUSTOMERS, null, "en", "who owes most money?");
        assertEquals(VoiceStatus.SUCCESS, resp.getStatus());
        assertTrue(resp.getConversationalSummary().getItems().isEmpty());
        assertTrue(resp.getConversationalSummary().getSpokenText().contains("no customers with outstanding dues"));
    }

    @Test
    @DisplayName("Intent 7: RECENT_TRANSACTIONS - returns recent transaction logs")
    void testRecentTransactions() {
        LedgerEntry entry = new LedgerEntry(sampleUser, customer1, LedgerEntryType.CREDIT_GIVEN, new BigDecimal("450.00"), "milk", LocalDateTime.now(), null);
        entry.setId(101L);

        when(ledgerEntryRepository.findTop10ByUserIdOrderByTransactionDateDesc(1L)).thenReturn(List.of(entry));

        VoiceInterpretResponse resp = biService.processBiQuery(1L, VoiceIntent.RECENT_TRANSACTIONS, null, "hi", "हाल के लेन-देन दिखाओ");
        assertEquals(VoiceStatus.SUCCESS, resp.getStatus());
        ConversationalSummaryDto summary = resp.getConversationalSummary();
        assertNotNull(summary);
        assertEquals(1, summary.getItems().size());
        assertEquals("Suresh Gupta", summary.getItems().get(0).get("customerName"));
        assertEquals(new BigDecimal("450.00"), summary.getItems().get(0).get("amount"));
        assertTrue(summary.getSpokenText().contains("हाल के 1 लेन-देन"));
    }

    @Test
    @DisplayName("Strict Tenant Isolation: All database queries must use authenticated userId only")
    void testTenantIsolationEnforced() {
        Long shopkeeperA = 100L;
        when(customerRepository.findByUserIdAndArchivedFalseOrderByNameAsc(shopkeeperA)).thenReturn(Collections.emptyList());
        when(ledgerEntryRepository.findCustomerBalancesByUserId(shopkeeperA)).thenReturn(Collections.emptyList());

        biService.processBiQuery(shopkeeperA, VoiceIntent.TOP_OUTSTANDING_CUSTOMERS, null, "en", "top debtors");

        // Verify calls were strictly scoped to shopkeeperA (100L)
        verify(customerRepository).findByUserIdAndArchivedFalseOrderByNameAsc(100L);
        verify(ledgerEntryRepository).findCustomerBalancesByUserId(100L);
        verify(ledgerEntryRepository, never()).findCustomerBalancesByUserId(1L);
    }

    @Test
    @DisplayName("Read-Only Safety: Voice BI queries must never modify database or request confirmation")
    void testReadOnlySafetyNoMutations() {
        VoiceInterpretResponse resp = biService.processBiQuery(1L, VoiceIntent.TODAY_CREDIT_SUMMARY, null, "hi", "आज कितना उधार दिया?");
        assertFalse(resp.isRequiresConfirmation(), "Read-only query must not require confirmation modal");
        assertTrue(resp.isConversationalBi(), "Must be flagged as conversational BI");

        // Verify zero save/delete calls were made on any repository
        verify(ledgerEntryRepository, never()).save(any());
        verify(expenseRepository, never()).save(any());
        verify(customerRepository, never()).save(any());
    }
}
