package com.dukaanvoice.integration;

import com.dukaanvoice.dto.*;
import com.dukaanvoice.dto.voice.VoiceIntent;
import com.dukaanvoice.dto.voice.VoiceInterpretResponse;
import com.dukaanvoice.entity.LedgerEntry;
import com.dukaanvoice.entity.LedgerEntryType;
import com.dukaanvoice.entity.PaymentMode;
import com.dukaanvoice.repository.ExpenseRepository;
import com.dukaanvoice.repository.LedgerEntryRepository;
import com.dukaanvoice.service.ConversationalBiService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class TimezoneConsistencyIntegrationTest {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final Instant MIDNIGHT_PLUS_22M_IST = Instant.parse("2026-12-01T18:52:00Z"); // 2026-12-02 00:22:00 IST

    @TestConfiguration
    static class FixedClockTestConfig {
        static final AtomicReference<Clock> CURRENT_CLOCK =
                new AtomicReference<>(Clock.fixed(MIDNIGHT_PLUS_22M_IST, IST));

        @Bean
        @Primary
        public Clock testBusinessClock() {
            return new Clock() {
                @Override
                public ZoneId getZone() {
                    return CURRENT_CLOCK.get().getZone();
                }

                @Override
                public Clock withZone(ZoneId zone) {
                    return CURRENT_CLOCK.get().withZone(zone);
                }

                @Override
                public Instant instant() {
                    return CURRENT_CLOCK.get().instant();
                }
            };
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private LedgerEntryRepository ledgerEntryRepository;

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private ConversationalBiService conversationalBiService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private TimeZone originalDefaultTimeZone;

    @BeforeEach
    void setUp() {
        originalDefaultTimeZone = TimeZone.getDefault();
        FixedClockTestConfig.CURRENT_CLOCK.set(Clock.fixed(MIDNIGHT_PLUS_22M_IST, IST));
    }

    @AfterEach
    void tearDown() {
        TimeZone.setDefault(originalDefaultTimeZone);
        FixedClockTestConfig.CURRENT_CLOCK.set(Clock.fixed(MIDNIGHT_PLUS_22M_IST, IST));
    }

    private AuthResponse registerShopkeeper(String email) throws Exception {
        RegisterRequest req = new RegisterRequest(
                email, "Password@123", "Test Shopkeeper", "Test Kirana", "9876543210", "en"
        );
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readValue(res.getResponse().getContentAsString(), AuthResponse.class);
    }

    private CustomerResponse createCustomer(String token, String name) throws Exception {
        CustomerCreateRequest req = new CustomerCreateRequest(name, "9811111111", "Market", null);
        MvcResult res = mockMvc.perform(post("/api/customers")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readValue(res.getResponse().getContentAsString(), CustomerResponse.class);
    }

    @Test
    @DisplayName("Tests 1, 2, 4 & 7: Midnight IST ledger & expense creation under UTC JVM aligns Dashboard, Reports, and Voice BI")
    void testMidnightIstLedgerAndExpenseConsistencyUnderUtcJvm() throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        FixedClockTestConfig.CURRENT_CLOCK.set(Clock.fixed(MIDNIGHT_PLUS_22M_IST, IST));

        AuthResponse auth = registerShopkeeper("midnight.ist.test@example.com");
        String token = auth.getToken();
        Long userId = auth.getUser().getId();
        CustomerResponse customer = createCustomer(token, "Ramesh Midnight");

        // 1. Create ledger entry WITHOUT transactionDate at 2026-12-01T18:52:00Z (2 Dec 00:22 IST)
        String ledgerBody = String.format(
                "{\"customerId\":%d,\"entryType\":\"CREDIT_GIVEN\",\"amount\":500.00,\"notes\":\"Midnight milk\",\"idempotencyKey\":\"TZ-LEDGER-1\"}",
                customer.getId()
        );
        MvcResult ledgerRes = mockMvc.perform(post("/api/ledger/entries")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ledgerBody))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode ledgerJson = objectMapper.readTree(ledgerRes.getResponse().getContentAsString());
        assertEquals("2026-12-01T18:52:00Z", ledgerJson.get("transactionDate").asText(),
                "Serialized transactionDate must include UTC 'Z' and preserve exact instant");

        // Verify read back under BOTH JVM UTC and JVM Asia/Kolkata returns the exact same Instant
        Long entryId = ledgerJson.get("id").asLong();
        LedgerEntry readInUtc = ledgerEntryRepository.findById(entryId).orElseThrow();
        assertEquals(MIDNIGHT_PLUS_22M_IST, readInUtc.getTransactionDate());

        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
        LedgerEntry readInIst = ledgerEntryRepository.findById(entryId).orElseThrow();
        assertEquals(MIDNIGHT_PLUS_22M_IST, readInIst.getTransactionDate(),
                "Reading the same record under Asia/Kolkata JVM must yield the exact same Instant");

        // Switch back to UTC JVM to simulate production server for all read queries
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));

        // 2. Create expense WITHOUT expenseDate at 2026-12-01T18:52:00Z (2 Dec 00:22 IST)
        String expenseBody = "{\"amount\":120.00,\"description\":\"Midnight chai\",\"paymentMode\":\"CASH\",\"idempotencyKey\":\"TZ-EXP-1\"}";
        MvcResult expRes = mockMvc.perform(post("/api/expenses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expenseBody))
                .andExpect(status().isCreated())
                .andReturn();

        ExpenseResponse expenseResp = objectMapper.readValue(expRes.getResponse().getContentAsString(), ExpenseResponse.class);
        assertEquals(LocalDate.of(2026, 12, 2), expenseResp.getExpenseDate(),
                "Expense created at 00:22 IST on 2 Dec must default expenseDate to 2026-12-02 even on UTC JVM");

        // 3. Verify Dashboard stats report under 2 Dec IST
        MvcResult dashRes = mockMvc.perform(get("/api/dashboard/stats")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        DashboardStatsResponse stats = objectMapper.readValue(dashRes.getResponse().getContentAsString(), DashboardStatsResponse.class);
        assertEquals(new BigDecimal("500.00"), stats.getTodayCreditGiven());
        assertEquals(new BigDecimal("120.00"), stats.getTodayExpenses());

        // 4. Verify Reports API for 2026-12-02 includes both, and 2026-12-01 excludes both
        MvcResult repDec2Res = mockMvc.perform(get("/api/reports/daily?date=2026-12-02")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        DailyBusinessSummaryResponse repDec2 = objectMapper.readValue(repDec2Res.getResponse().getContentAsString(), DailyBusinessSummaryResponse.class);
        assertEquals(LocalDate.of(2026, 12, 2), repDec2.getDate());
        assertEquals(new BigDecimal("500.00"), repDec2.getCreditGiven());
        assertEquals(1L, repDec2.getCreditGivenCount());
        assertEquals(new BigDecimal("120.00"), repDec2.getExpenses());
        assertEquals(1L, repDec2.getExpensesCount());

        MvcResult repDec1Res = mockMvc.perform(get("/api/reports/daily?date=2026-12-01")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        DailyBusinessSummaryResponse repDec1 = objectMapper.readValue(repDec1Res.getResponse().getContentAsString(), DailyBusinessSummaryResponse.class);
        assertEquals(new BigDecimal("0.00"), repDec1.getCreditGiven());
        assertEquals(0L, repDec1.getCreditGivenCount());
        assertEquals(new BigDecimal("0.00"), repDec1.getExpenses());

        // 5. Verify Voice Assistant Daily Business Summary & Recent Transactions match 2 Dec IST
        VoiceInterpretResponse biSummary = conversationalBiService.processBiQuery(
                userId, VoiceIntent.DAILY_BUSINESS_SUMMARY, null, "en", "Today business summary");
        assertEquals(LocalDate.of(2026, 12, 2), biSummary.getConversationalSummary().getTargetDate());
        assertEquals("₹500.00", biSummary.getConversationalSummary().getMetrics().get("Credit Given"));
        assertEquals("₹120.00", biSummary.getConversationalSummary().getMetrics().get("Shop Expenses"));

        VoiceInterpretResponse biRecent = conversationalBiService.processBiQuery(
                userId, VoiceIntent.RECENT_TRANSACTIONS, null, "en", "Show recent transactions");
        List<Map<String, Object>> recentItems = biRecent.getConversationalSummary().getItems();
        assertEquals(1, recentItems.size());
        assertEquals("02 Dec, 12:22 AM", recentItems.get(0).get("transactionDate"),
                "Voice recent transactions must format timestamp in Asia/Kolkata (02 Dec, 12:22 AM)");
    }

    @Test
    @DisplayName("Test 3: Business-day half-open boundary 18:29:59Z (Dec 1) vs 18:30:00Z (Dec 2)")
    void testBusinessDayBoundaryHalfOpenInterval() throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        AuthResponse auth = registerShopkeeper("boundary.test@example.com");
        String token = auth.getToken();
        CustomerResponse customer = createCustomer(token, "Boundary Customer");

        // 2026-12-01T18:29:59Z == 2026-12-01 23:59:59 IST (belongs to 1 Dec)
        FixedClockTestConfig.CURRENT_CLOCK.set(Clock.fixed(Instant.parse("2026-12-01T18:29:59Z"), IST));
        mockMvc.perform(post("/api/ledger/entries")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(
                                "{\"customerId\":%d,\"entryType\":\"CREDIT_GIVEN\",\"amount\":111.00,\"idempotencyKey\":\"BND-1\"}",
                                customer.getId())))
                .andExpect(status().isCreated());

        // 2026-12-01T18:30:00Z == 2026-12-02 00:00:00 IST (belongs to 2 Dec)
        FixedClockTestConfig.CURRENT_CLOCK.set(Clock.fixed(Instant.parse("2026-12-01T18:30:00Z"), IST));
        mockMvc.perform(post("/api/ledger/entries")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(
                                "{\"customerId\":%d,\"entryType\":\"CREDIT_GIVEN\",\"amount\":222.00,\"idempotencyKey\":\"BND-2\"}",
                                customer.getId())))
                .andExpect(status().isCreated());

        MvcResult dec1Res = mockMvc.perform(get("/api/reports/daily?date=2026-12-01")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        DailyBusinessSummaryResponse dec1 = objectMapper.readValue(dec1Res.getResponse().getContentAsString(), DailyBusinessSummaryResponse.class);
        assertEquals(new BigDecimal("111.00"), dec1.getCreditGiven());
        assertEquals(1L, dec1.getCreditGivenCount());

        MvcResult dec2Res = mockMvc.perform(get("/api/reports/daily?date=2026-12-02")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        DailyBusinessSummaryResponse dec2 = objectMapper.readValue(dec2Res.getResponse().getContentAsString(), DailyBusinessSummaryResponse.class);
        assertEquals(new BigDecimal("222.00"), dec2.getCreditGiven());
        assertEquals(1L, dec2.getCreditGivenCount());
    }

    @Test
    @DisplayName("Test 6 & Manual Date: Existing UTC TIMESTAMP rows and manually supplied IST transactionDate resolve accurately")
    void testManualIstTransactionDateAndHistoricalUtcRowCompatibility() throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        AuthResponse auth = registerShopkeeper("historical.test@example.com");
        String token = auth.getToken();
        Long userId = auth.getUser().getId();
        CustomerResponse customer = createCustomer(token, "Historical Customer");

        // 1. Simulate manually supplied LocalDateTime in IST wall-clock ("2026-12-02T00:22:00")
        String manualBody = String.format(
                "{\"customerId\":%d,\"entryType\":\"PAYMENT_RECEIVED\",\"amount\":300.00,\"transactionDate\":\"2026-12-02T00:22:00\",\"idempotencyKey\":\"MANUAL-IST-1\"}",
                customer.getId()
        );
        MvcResult manualRes = mockMvc.perform(post("/api/ledger/entries")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(manualBody))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode manualJson = objectMapper.readTree(manualRes.getResponse().getContentAsString());
        assertEquals("2026-12-01T18:52:00Z", manualJson.get("transactionDate").asText(),
                "Manually supplied LocalDateTime 2026-12-02T00:22:00 must be interpreted as Asia/Kolkata -> 2026-12-01T18:52:00Z");

        // 2. Insert a historical UTC TIMESTAMP row directly via JDBC UTC OffsetDateTime simulating existing pre-fix production MySQL row
        OffsetDateTime historicalUtcOdt = OffsetDateTime.ofInstant(MIDNIGHT_PLUS_22M_IST, ZoneOffset.UTC);
        jdbcTemplate.update(
                "INSERT INTO ledger_entries (user_id, customer_id, entry_type, amount, notes, transaction_date, idempotency_key, created_at, updated_at) " +
                        "VALUES (?, ?, 'CREDIT_GIVEN', 450.00, 'Historical pre-fix row', ?, 'HIST-UTC-1', ?, ?)",
                ps -> {
                    ps.setLong(1, userId);
                    ps.setLong(2, customer.getId());
                    ps.setObject(3, historicalUtcOdt);
                    ps.setObject(4, historicalUtcOdt);
                    ps.setObject(5, historicalUtcOdt);
                }
        );

        // Verify the persisted historical row still reads back as the exact same UTC instant under both UTC & IST JVMs
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        LedgerEntry historicalUtcRead = ledgerEntryRepository.findByUserIdAndIdempotencyKey(userId, "HIST-UTC-1").orElseThrow();
        assertEquals(MIDNIGHT_PLUS_22M_IST, historicalUtcRead.getTransactionDate());

        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
        LedgerEntry historicalEntity = ledgerEntryRepository.findByUserIdAndIdempotencyKey(userId, "HIST-UTC-1").orElseThrow();
        assertEquals(MIDNIGHT_PLUS_22M_IST, historicalEntity.getTransactionDate());
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));

        // Verify 2 Dec IST report includes BOTH the manual IST row (300 payment) and historical UTC row (450 credit)
        MvcResult dec2Res = mockMvc.perform(get("/api/reports/daily?date=2026-12-02")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        DailyBusinessSummaryResponse dec2 = objectMapper.readValue(dec2Res.getResponse().getContentAsString(), DailyBusinessSummaryResponse.class);
        assertEquals(new BigDecimal("450.00"), dec2.getCreditGiven());
        assertEquals(new BigDecimal("300.00"), dec2.getPaymentReceived());
    }
}
