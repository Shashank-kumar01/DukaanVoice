package com.dukaanvoice.config;

import com.dukaanvoice.entity.*;
import com.dukaanvoice.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * Idempotent initializer for pre-configured hackathon demo accounts.
 * Activates ONLY when dukaanvoice.demo-data.enabled is explicitly set to true.
 * Defaults to false across development and production configurations.
 * Guarantees that existing accounts and passwords are never modified or overwritten.
 */
@Component
@ConditionalOnProperty(name = "dukaanvoice.demo-data.enabled", havingValue = "true", matchIfMissing = false)
public class DemoDataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);

    public static final String RAMESH_EMAIL = "ramesh.kirana@example.com";
    public static final String SURESH_EMAIL = "suresh.store@example.com";
    public static final String DEMO_PASSWORD = "Password@123";

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final CustomerRepository customerRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final ExpenseRepository expenseRepository;
    private final PasswordEncoder passwordEncoder;

    public DemoDataInitializer(UserRepository userRepository,
                               CategoryRepository categoryRepository,
                               CustomerRepository customerRepository,
                               LedgerEntryRepository ledgerEntryRepository,
                               ExpenseRepository expenseRepository,
                               PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.customerRepository = customerRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.expenseRepository = expenseRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        log.info("DemoDataInitializer: DUKAANVOICE_DEMO_DATA_ENABLED=true. Checking demo Kirana accounts...");
        initRameshStore();
        initSureshStore();
        log.info("DemoDataInitializer: Demo account check completed.");
    }

    private void initRameshStore() {
        if (userRepository.existsByEmail(RAMESH_EMAIL)) {
            log.info("DemoDataInitializer: Demo account '{}' already exists. Skipping initialization to protect existing user data.", RAMESH_EMAIL);
            return;
        }

        log.info("DemoDataInitializer: Creating demo Kirana account '{}' (Ramesh Kumar)...", RAMESH_EMAIL);
        User ramesh = new User(
                RAMESH_EMAIL,
                passwordEncoder.encode(DEMO_PASSWORD),
                "Ramesh Kumar",
                "Ramesh Kirana Store",
                "+91 98765 43210",
                "hi"
        );
        ramesh = userRepository.save(ramesh);

        // Categories
        Category catStock = categoryRepository.save(new Category(ramesh, "Wholesale Stock / Maal", "EXPENSE"));
        Category catRent = categoryRepository.save(new Category(ramesh, "Shop Rent / Kiraya", "EXPENSE"));
        Category catElectricity = categoryRepository.save(new Category(ramesh, "Electricity & Utilities", "EXPENSE"));
        Category catRefreshments = categoryRepository.save(new Category(ramesh, "Tea & Refreshments / Chai Paani", "EXPENSE"));
        Category catPackaging = categoryRepository.save(new Category(ramesh, "Packaging & Bags", "EXPENSE"));

        // Customers
        Customer priya = customerRepository.save(new Customer(ramesh, "Priya Sharma", "+91 98234 56789", "House 42, Gali No. 3, Near Shiv Mandir", "Regular monthly buyer; prefers paying on 1st of month"));
        Customer amit = customerRepository.save(new Customer(ramesh, "Amit Patel", "+91 98345 67890", "Shop 7, Main Market, Chandni Chowk", "Daily milk and bread customer; pays weekly"));
        Customer sunita = customerRepository.save(new Customer(ramesh, "Sunita Devi", "+91 98456 78901", "Flat 102, Shanti Apartments", "Buys household spices, pulses, and oil"));
        Customer rajesh = customerRepository.save(new Customer(ramesh, "Rajesh Gupta", "+91 98567 89012", "Corner Tea Stall", "Tea stall owner; settles account every weekend"));

        // Ledger entries (Udhaar / Jama)
        Instant now = Instant.now();
        LocalDate today = LocalDate.now(ZoneId.of(BusinessTimeConfig.DEFAULT_BUSINESS_TIMEZONE));
        ledgerEntryRepository.save(new LedgerEntry(ramesh, priya, LedgerEntryType.CREDIT_GIVEN, new BigDecimal("540.00"), "5kg Aashirvaad Atta + 1L Fortune Mustard Oil", now.minus(5, ChronoUnit.DAYS), "IDEMP-DEMO-RAMESH-001"));
        ledgerEntryRepository.save(new LedgerEntry(ramesh, priya, LedgerEntryType.CREDIT_GIVEN, new BigDecimal("380.00"), "Toor Dal 1kg, Sugar 2kg, Tata Salt 1 packet", now.minus(3, ChronoUnit.DAYS), "IDEMP-DEMO-RAMESH-002"));
        ledgerEntryRepository.save(new LedgerEntry(ramesh, priya, LedgerEntryType.PAYMENT_RECEIVED, new BigDecimal("500.00"), "Received via GooglePay UPI", now.minus(1, ChronoUnit.DAYS), "IDEMP-DEMO-RAMESH-003"));

        ledgerEntryRepository.save(new LedgerEntry(ramesh, amit, LedgerEntryType.CREDIT_GIVEN, new BigDecimal("250.00"), "Amul Gold Milk 3L + Bread + Butter", now.minus(2, ChronoUnit.DAYS), "IDEMP-DEMO-RAMESH-004"));
        ledgerEntryRepository.save(new LedgerEntry(ramesh, amit, LedgerEntryType.PAYMENT_RECEIVED, new BigDecimal("250.00"), "Cash paid at counter - settled", now, "IDEMP-DEMO-RAMESH-005"));

        ledgerEntryRepository.save(new LedgerEntry(ramesh, sunita, LedgerEntryType.CREDIT_GIVEN, new BigDecimal("1450.00"), "Monthly Ration Kit: Rice 10kg, Pulses, Spices", now.minus(4, ChronoUnit.DAYS), "IDEMP-DEMO-RAMESH-006"));

        ledgerEntryRepository.save(new LedgerEntry(ramesh, rajesh, LedgerEntryType.CREDIT_GIVEN, new BigDecimal("620.00"), "Wagh Bakri Tea 2kg + Sugar 5kg", now.minus(3, ChronoUnit.DAYS), "IDEMP-DEMO-RAMESH-007"));
        ledgerEntryRepository.save(new LedgerEntry(ramesh, rajesh, LedgerEntryType.PAYMENT_RECEIVED, new BigDecimal("300.00"), "Partial cash payment", now.minus(1, ChronoUnit.DAYS), "IDEMP-DEMO-RAMESH-008"));

        // Expenses
        expenseRepository.save(new Expense(ramesh, catStock, new BigDecimal("4200.00"), "Khari Baoli wholesale market - Basmati rice & oil tins", PaymentMode.UPI, today, "IDEMP-EXP-RAMESH-001"));
        expenseRepository.save(new Expense(ramesh, catRefreshments, new BigDecimal("120.00"), "Chai and samosa for shop helper and delivery boy", PaymentMode.CASH, today, "IDEMP-EXP-RAMESH-002"));
        expenseRepository.save(new Expense(ramesh, catPackaging, new BigDecimal("250.00"), "Plastic & cloth carry bags bundle", PaymentMode.CASH, today.minusDays(1), "IDEMP-EXP-RAMESH-003"));
        expenseRepository.save(new Expense(ramesh, catElectricity, new BigDecimal("1150.00"), "BSES Yamuna electricity bill for shop", PaymentMode.UPI, today.minusDays(2), "IDEMP-EXP-RAMESH-004"));

        log.info("DemoDataInitializer: Successfully created demo store for Ramesh Kumar with initial customers, ledger, and expenses.");
    }

    private void initSureshStore() {
        if (userRepository.existsByEmail(SURESH_EMAIL)) {
            log.info("DemoDataInitializer: Demo account '{}' already exists. Skipping initialization.", SURESH_EMAIL);
            return;
        }

        log.info("DemoDataInitializer: Creating multi-tenant demo account '{}' (Suresh Verma)...", SURESH_EMAIL);
        User suresh = new User(
                SURESH_EMAIL,
                passwordEncoder.encode(DEMO_PASSWORD),
                "Suresh Verma",
                "Verma Daily Needs",
                "+91 98111 22334",
                "en"
        );
        suresh = userRepository.save(suresh);

        categoryRepository.save(new Category(suresh, "Inventory Purchase", "EXPENSE"));
        categoryRepository.save(new Category(suresh, "Shop Rent", "EXPENSE"));

        Customer vikram = customerRepository.save(new Customer(suresh, "Vikram Singh", "+91 98678 90123", "A-45, Sector 18, Noida", "Office supplies and snacks customer"));
        ledgerEntryRepository.save(new LedgerEntry(suresh, vikram, LedgerEntryType.CREDIT_GIVEN, new BigDecimal("850.00"), "Stationery and biscuits", Instant.now().minus(2, ChronoUnit.DAYS), "IDEMP-DEMO-SURESH-001"));

        log.info("DemoDataInitializer: Successfully created multi-tenant demo store for Suresh Verma.");
    }
}
