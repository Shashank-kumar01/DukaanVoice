package com.dukaanvoice.integration;

import com.dukaanvoice.config.BusinessTimeConfig;
import com.dukaanvoice.dto.*;
import com.dukaanvoice.entity.*;
import com.dukaanvoice.repository.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Isolated MySQL 8 timezone verification suite against localhost dukaanvoice_tz_verify.
 *
 * Strictly opt-in: skipped during regular H2 builds unless DUKAANVOICE_MYSQL8_VERIFY=true
 * and SPRING_DATASOURCE_URL explicitly targets localhost/127.0.0.1 dukaanvoice_tz_verify.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("prod")
@ContextConfiguration(initializers = MySql8TimezoneVerificationTest.TargetDatabaseSafetyInitializer.class)
@Tag("mysql8-verify")
@EnabledIfEnvironmentVariable(named = "DUKAANVOICE_MYSQL8_VERIFY", matches = "true")
public class MySql8TimezoneVerificationTest {

    private static final Pattern STRICT_VERIFY_URL_PATTERN = Pattern.compile(
            "^jdbc:mysql://(localhost|127\\.0\\.0\\.1):3306/dukaanvoice_tz_verify\\?useSSL=false&serverTimezone=UTC&forceConnectionTimeZoneToSession=true&allowPublicKeyRetrieval=true$"
    );
    private static final Set<String> UTC_ZONE_ALIASES = Set.of("+00:00", "UTC", "Z", "GMT", "Etc/UTC", "+0000", "+00", "00:00");

    static void assertSafeVerifyDatasourceUrl(String url, String source) {
        if (url == null
                || url.contains("\n")
                || url.contains("\r")
                || !STRICT_VERIFY_URL_PATTERN.matcher(url).matches()) {
            throw new IllegalStateException(
                    "Refusing to run MySQL 8 verification (" + source + "): URL must strictly match "
                            + STRICT_VERIFY_URL_PATTERN.pattern());
        }
    }

    static class TargetDatabaseSafetyInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {
        @Override
        public void initialize(ConfigurableApplicationContext applicationContext) {
            String url = applicationContext.getEnvironment().getProperty("spring.datasource.url");
            assertSafeVerifyDatasourceUrl(url, "TargetDatabaseSafetyInitializer");
        }
    }

    private static final Instant TARGET_UTC_INSTANT = Instant.parse("2026-12-01T18:52:00Z"); // 2026-12-02 00:22:00 IST

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private LedgerEntryRepository ledgerEntryRepository;

    @Autowired
    private Clock businessClock;

    @Value("${spring.jpa.hibernate.ddl-auto}")
    private String ddlAuto;

    @Value("${spring.jpa.properties.hibernate.jdbc.time_zone:}")
    private String hibernateJdbcTimeZone;

    @Value("${spring.datasource.url:}")
    private String datasourceUrl;

    @Value("${dukaanvoice.timezone:}")
    private String dukaanvoiceTimezone;

    private TimeZone originalDefaultTimeZone;
    private final List<Long> createdUserIds = new ArrayList<>();

    @BeforeAll
    static void verifyIsolatedTargetDatabase() {
        assertSafeVerifyDatasourceUrl(System.getenv("SPRING_DATASOURCE_URL"), "@BeforeAll");
    }

    @BeforeEach
    void setUp() {
        originalDefaultTimeZone = TimeZone.getDefault();
        createdUserIds.clear();
    }

    @AfterEach
    void tearDown() {
        for (Long userId : createdUserIds) {
            jdbcTemplate.update("DELETE FROM ledger_entries WHERE user_id = ?", userId);
            jdbcTemplate.update("DELETE FROM expenses WHERE user_id = ?", userId);
            jdbcTemplate.update("DELETE FROM customers WHERE user_id = ?", userId);
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
        }
        createdUserIds.clear();
        TimeZone.setDefault(originalDefaultTimeZone);
    }

    private AuthResponse registerIsolatedShopkeeper(String emailPrefix) throws Exception {
        String email = emailPrefix + "." + System.nanoTime() + "@example.com";
        RegisterRequest req = new RegisterRequest(
                email, "Password@123", "Verify Shopkeeper", "Verify Kirana", "9876543210", "en"
        );
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        AuthResponse auth = objectMapper.readValue(res.getResponse().getContentAsString(), AuthResponse.class);
        Long userId = auth.getUser().getId();
        createdUserIds.add(userId);
        return auth;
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

    private void assertMysqlSessionTimezoneIsUtc() {
        String sessionTz = jdbcTemplate.queryForObject("SELECT @@session.time_zone", String.class);
        String globalTz = jdbcTemplate.queryForObject("SELECT @@global.time_zone", String.class);
        String systemTz = jdbcTemplate.queryForObject("SELECT @@system_time_zone", String.class);

        boolean isExplicitUtc = sessionTz != null && UTC_ZONE_ALIASES.contains(sessionTz.trim());
        boolean isSystemUtc = "SYSTEM".equalsIgnoreCase(sessionTz)
                && systemTz != null
                && UTC_ZONE_ALIASES.contains(systemTz.trim());

        String diagnostics = String.format(
                "[session.time_zone=%s, global.time_zone=%s, system_time_zone=%s, hibernate.jdbc.time_zone=%s, dukaanvoice.timezone=%s, jvm.default=%s, datasource.url=%s]",
                sessionTz, globalTz, systemTz, hibernateJdbcTimeZone, dukaanvoiceTimezone, TimeZone.getDefault().getID(), datasourceUrl
        );

        assertTrue(isExplicitUtc || isSystemUtc,
                "MySQL connection @@session.time_zone must resolve to UTC (+00:00 / UTC / GMT / Etc/UTC) so Hibernate UTC_CALENDAR parameters match MySQL storage. " + diagnostics);
    }

    @Test
    @DisplayName("1. Verify MySQL 8 isolated schema, Flyway V1-V4, prod validate profile, and UTC session timezone")
    void testMysql8IsolatedSchemaFlywayAndProdConfiguration() {
        String activeDb = jdbcTemplate.queryForObject("SELECT DATABASE()", String.class);
        assertEquals("dukaanvoice_tz_verify", activeDb);

        String mysqlVersion = jdbcTemplate.queryForObject("SELECT VERSION()", String.class);
        assertNotNull(mysqlVersion);
        assertTrue(mysqlVersion.startsWith("8."), "Expected MySQL 8.x, got: " + mysqlVersion);

        Integer appliedMigrations = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version IN ('1','2','3','4') AND success = 1",
                Integer.class
        );
        assertEquals(4, appliedMigrations, "All Flyway migrations V1-V4 must be applied");

        assertEquals("validate", ddlAuto);
        assertEquals("UTC", hibernateJdbcTimeZone);
        assertEquals(ZoneId.of(BusinessTimeConfig.DEFAULT_BUSINESS_TIMEZONE), businessClock.getZone());
        assertMysqlSessionTimezoneIsUtc();
    }

    @Test
    @DisplayName("2. Write & read 2026-12-01T18:52:00Z in MySQL 8, verify session UTC, epoch 1796151120, and projections")
    void testExplicitInstantWriteRead_2026_12_01T18_52_00Z() throws Exception {
        assertMysqlSessionTimezoneIsUtc();

        AuthResponse auth = registerIsolatedShopkeeper("mysql8.instant");
        Long userId = auth.getUser().getId();
        String token = auth.getToken();
        CustomerResponse customerDto = createCustomer(token, "Ramesh MySQL8");

        User user = userRepository.findById(userId).orElseThrow();
        Customer customer = customerRepository.findByIdAndUserId(customerDto.getId(), userId).orElseThrow();

        // Write explicit UTC instant 2026-12-01T18:52:00Z (2026-12-02 00:22:00 IST)
        LedgerEntry saved = ledgerEntryRepository.save(new LedgerEntry(
                user, customer, LedgerEntryType.CREDIT_GIVEN, new BigDecimal("500.00"),
                "Direct Instant write", TARGET_UTC_INSTANT, "MYSQL8-INSTANT-1"
        ));

        // Verify physical UTC timestamp stored in MySQL 8
        String sessionTz = jdbcTemplate.queryForObject("SELECT @@session.time_zone", String.class);
        Long storedEpochSeconds = jdbcTemplate.queryForObject(
                "SELECT UNIX_TIMESTAMP(transaction_date) FROM ledger_entries WHERE id = ?",
                Long.class, saved.getId()
        );
        assertEquals(1796151120L, storedEpochSeconds,
                String.format("MySQL 8 TIMESTAMP must store exact UTC epoch 1796151120 for 2026-12-01T18:52:00Z [@@session.time_zone=%s, hibernate.jdbc.time_zone=%s, jvm.default=%s, url=%s]",
                        sessionTz, hibernateJdbcTimeZone, TimeZone.getDefault().getID(), datasourceUrl));

        String storedUtcFormatted = jdbcTemplate.queryForObject(
                "SELECT DATE_FORMAT(CONVERT_TZ(transaction_date, @@session.time_zone, '+00:00'), '%Y-%m-%d %H:%i:%s') FROM ledger_entries WHERE id = ?",
                String.class, saved.getId()
        );
        assertEquals("2026-12-01 18:52:00", storedUtcFormatted);

        // Runtime TimeZone.setDefault check (note: cold-boot JVM timezone must still be tested via separate -Duser.timezone runs)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        assertEquals(TARGET_UTC_INSTANT, ledgerEntryRepository.findById(saved.getId()).orElseThrow().getTransactionDate());

        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
        assertEquals(TARGET_UTC_INSTANT, ledgerEntryRepository.findById(saved.getId()).orElseThrow().getTransactionDate());
        TimeZone.setDefault(originalDefaultTimeZone);

        // Manual LocalDateTime API input ("2026-12-02T00:22:00" IST) -> serialized as "2026-12-01T18:52:00Z"
        String manualBody = String.format(
                "{\"customerId\":%d,\"entryType\":\"PAYMENT_RECEIVED\",\"amount\":200.00,\"transactionDate\":\"2026-12-02T00:22:00\",\"idempotencyKey\":\"MYSQL8-MANUAL-1\"}",
                customerDto.getId()
        );
        MvcResult apiRes = mockMvc.perform(post("/api/ledger/entries")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(manualBody))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(apiRes.getResponse().getContentAsString());
        assertEquals("2026-12-01T18:52:00Z", json.get("transactionDate").asText());

        // Verify MySQL 8 MAX(l.transactionDate) interface projections convert cleanly to Instant
        SingleCustomerBalanceProjection singleBal = ledgerEntryRepository.findBalanceByUserIdAndCustomerId(userId, customerDto.getId());
        assertEquals(TARGET_UTC_INSTANT, singleBal.getLastTransaction());

        List<CustomerBalanceProjection> allBalances = ledgerEntryRepository.findCustomerBalancesByUserId(userId);
        assertEquals(1, allBalances.size());
        assertEquals(TARGET_UTC_INSTANT, allBalances.get(0).getLastTransaction());
    }

    @Test
    @DisplayName("3. Verify IST half-open day boundary queries and daily report API on real MySQL 8")
    void testMysql8IstHalfOpenDailyBoundaries() throws Exception {
        AuthResponse auth = registerIsolatedShopkeeper("mysql8.boundary");
        Long userId = auth.getUser().getId();
        String token = auth.getToken();
        CustomerResponse customerDto = createCustomer(token, "Boundary MySQL8");

        User user = userRepository.findById(userId).orElseThrow();
        Customer customer = customerRepository.findByIdAndUserId(customerDto.getId(), userId).orElseThrow();

        // 1 Dec 2026 23:59:59 IST -> belongs to 2026-12-01
        ledgerEntryRepository.save(new LedgerEntry(
                user, customer, LedgerEntryType.CREDIT_GIVEN, new BigDecimal("100.00"),
                "Just before IST midnight", Instant.parse("2026-12-01T18:29:59Z"), "MYSQL8-BND-1"
        ));
        // 2 Dec 2026 00:00:00 IST -> belongs to 2026-12-02
        ledgerEntryRepository.save(new LedgerEntry(
                user, customer, LedgerEntryType.CREDIT_GIVEN, new BigDecimal("250.00"),
                "Exact IST midnight", Instant.parse("2026-12-01T18:30:00Z"), "MYSQL8-BND-2"
        ));
        // 2 Dec 2026 00:22:00 IST -> belongs to 2026-12-02
        ledgerEntryRepository.save(new LedgerEntry(
                user, customer, LedgerEntryType.CREDIT_GIVEN, new BigDecimal("500.00"),
                "Midnight plus 22m IST", TARGET_UTC_INSTANT, "MYSQL8-BND-3"
        ));

        // Expense explicitly dated 2026-12-02
        mockMvc.perform(post("/api/expenses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":120.00,\"description\":\"Midnight tea\",\"paymentMode\":\"CASH\",\"expenseDate\":\"2026-12-02\",\"idempotencyKey\":\"MYSQL8-EXP-1\"}"))
                .andExpect(status().isCreated());

        MvcResult dec1Res = mockMvc.perform(get("/api/reports/daily?date=2026-12-01")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        DailyBusinessSummaryResponse dec1 = objectMapper.readValue(dec1Res.getResponse().getContentAsString(), DailyBusinessSummaryResponse.class);
        assertEquals(new BigDecimal("100.00"), dec1.getCreditGiven());
        assertEquals(1L, dec1.getCreditGivenCount());
        assertEquals(new BigDecimal("0.00"), dec1.getExpenses());

        MvcResult dec2Res = mockMvc.perform(get("/api/reports/daily?date=2026-12-02")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        DailyBusinessSummaryResponse dec2 = objectMapper.readValue(dec2Res.getResponse().getContentAsString(), DailyBusinessSummaryResponse.class);
        assertEquals(LocalDate.of(2026, 12, 2), dec2.getDate());
        assertEquals(new BigDecimal("750.00"), dec2.getCreditGiven());
        assertEquals(2L, dec2.getCreditGivenCount());
        assertEquals(new BigDecimal("120.00"), dec2.getExpenses());
        assertEquals(1L, dec2.getExpensesCount());
    }

    @Test
    @DisplayName("4. Verify omitted transactionDate defaults cleanly and V1 TIMESTAMP(0) fractional-second handling")
    void testOmittedTransactionDateAndMysqlTimestampPrecision() throws Exception {
        AuthResponse auth = registerIsolatedShopkeeper("mysql8.omitted");
        Long userId = auth.getUser().getId();
        String token = auth.getToken();
        CustomerResponse customerDto = createCustomer(token, "Precision MySQL8");

        User user = userRepository.findById(userId).orElseThrow();
        Customer customer = customerRepository.findByIdAndUserId(customerDto.getId(), userId).orElseThrow();

        // A. Omitted transactionDate via HTTP API should default to Instant.now(businessClock) and serialize with 'Z'
        Instant before = Instant.now().truncatedTo(ChronoUnit.SECONDS).minusSeconds(1);
        String omittedBody = String.format(
                "{\"customerId\":%d,\"entryType\":\"CREDIT_GIVEN\",\"amount\":345.00,\"notes\":\"Omitted date test\",\"idempotencyKey\":\"MYSQL8-OMIT-1\"}",
                customerDto.getId()
        );
        MvcResult omitRes = mockMvc.perform(post("/api/ledger/entries")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(omittedBody))
                .andExpect(status().isCreated())
                .andReturn();
        Instant after = Instant.now().plusSeconds(2);

        JsonNode omitJson = objectMapper.readTree(omitRes.getResponse().getContentAsString());
        String txIso = omitJson.get("transactionDate").asText();
        assertTrue(txIso.endsWith("Z"), "API transactionDate must serialize as UTC Instant ending in 'Z', got: " + txIso);

        Long omittedEntryId = omitJson.get("id").asLong();
        Instant persistedOmitted = ledgerEntryRepository.findById(omittedEntryId).orElseThrow().getTransactionDate();
        assertFalse(persistedOmitted.isBefore(before) || persistedOmitted.isAfter(after),
                "Persisted default transactionDate should fall within current request window");

        LocalDate istToday = persistedOmitted.atZone(businessClock.getZone()).toLocalDate();
        MvcResult todayReportRes = mockMvc.perform(get("/api/reports/daily?date=" + istToday)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        DailyBusinessSummaryResponse todayReport = objectMapper.readValue(
                todayReportRes.getResponse().getContentAsString(), DailyBusinessSummaryResponse.class);
        assertEquals(new BigDecimal("345.00"), todayReport.getCreditGiven());

        // B. Flyway V1 TIMESTAMP (precision 0) strips/rounds fractional milliseconds (< 500ms rounds down to exact second)
        Instant subSecondInstant = Instant.parse("2026-12-01T18:52:00.123Z");
        LedgerEntry fractionalSaved = ledgerEntryRepository.save(new LedgerEntry(
                user, customer, LedgerEntryType.PAYMENT_RECEIVED, new BigDecimal("50.00"),
                "Sub-second precision check", subSecondInstant, "MYSQL8-FRAC-1"
        ));
        Instant reloadedFractional = ledgerEntryRepository.findById(fractionalSaved.getId()).orElseThrow().getTransactionDate();
        assertEquals(0, reloadedFractional.getNano(), "V1 MySQL TIMESTAMP has 0 fractional-second digits");
        assertEquals(TARGET_UTC_INSTANT, reloadedFractional);
    }
}
