package com.dukaanvoice.config;

import com.dukaanvoice.entity.*;
import com.dukaanvoice.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DemoDataInitializerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private DemoDataInitializer demoDataInitializer;

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(DemoDataInitializer.class);

    @BeforeEach
    void setUp() {
        demoDataInitializer = new DemoDataInitializer(
                userRepository,
                categoryRepository,
                customerRepository,
                ledgerEntryRepository,
                expenseRepository,
                passwordEncoder
        );
    }

    @Test
    @DisplayName("Should create demo accounts and initial store data when neither account exists")
    void testDemoAccountsCreatedWhenNoneExist() {
        when(userRepository.existsByEmail(DemoDataInitializer.RAMESH_EMAIL)).thenReturn(false);
        when(userRepository.existsByEmail(DemoDataInitializer.SURESH_EMAIL)).thenReturn(false);
        when(passwordEncoder.encode(DemoDataInitializer.DEMO_PASSWORD)).thenReturn("$2a$10$mockHashedPassword");

        User mockRamesh = new User(DemoDataInitializer.RAMESH_EMAIL, "$2a$10$mockHashedPassword", "Ramesh Kumar", "Ramesh Kirana Store", "+91 98765 43210", "hi");
        mockRamesh.setId(101L);
        User mockSuresh = new User(DemoDataInitializer.SURESH_EMAIL, "$2a$10$mockHashedPassword", "Suresh Verma", "Verma Daily Needs", "+91 98111 22334", "en");
        mockSuresh.setId(102L);

        when(userRepository.save(any(User.class)))
                .thenReturn(mockRamesh)
                .thenReturn(mockSuresh);

        when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));
        when(customerRepository.save(any(Customer.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ledgerEntryRepository.save(any(LedgerEntry.class))).thenAnswer(inv -> inv.getArgument(0));
        when(expenseRepository.save(any(Expense.class))).thenAnswer(inv -> inv.getArgument(0));

        demoDataInitializer.run();

        // Verify users saved
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository, times(2)).save(userCaptor.capture());

        User savedRamesh = userCaptor.getAllValues().get(0);
        assertEquals(DemoDataInitializer.RAMESH_EMAIL, savedRamesh.getEmail());
        assertEquals("Ramesh Kumar", savedRamesh.getFullName());
        assertEquals("Ramesh Kirana Store", savedRamesh.getBusinessName());
        assertEquals("$2a$10$mockHashedPassword", savedRamesh.getPasswordHash());

        User savedSuresh = userCaptor.getAllValues().get(1);
        assertEquals(DemoDataInitializer.SURESH_EMAIL, savedSuresh.getEmail());
        assertEquals("Suresh Verma", savedSuresh.getFullName());
        assertEquals("Verma Daily Needs", savedSuresh.getBusinessName());

        // Verify store data seeded for Ramesh and Suresh
        verify(categoryRepository, atLeast(5)).save(any(Category.class));
        verify(customerRepository, atLeast(4)).save(any(Customer.class));
        verify(ledgerEntryRepository, atLeast(5)).save(any(LedgerEntry.class));
        verify(expenseRepository, atLeast(4)).save(any(Expense.class));
    }

    @Test
    @DisplayName("Should NEVER overwrite or modify existing accounts and existing passwords")
    void testExistingAccountsNeverOverwritten() {
        when(userRepository.existsByEmail(DemoDataInitializer.RAMESH_EMAIL)).thenReturn(true);
        when(userRepository.existsByEmail(DemoDataInitializer.SURESH_EMAIL)).thenReturn(true);

        demoDataInitializer.run();

        // Critical safety assertion: zero saves, zero password encoder calls
        verify(userRepository, never()).save(any(User.class));
        verify(passwordEncoder, never()).encode(anyString());
        verify(customerRepository, never()).save(any(Customer.class));
        verify(ledgerEntryRepository, never()).save(any(LedgerEntry.class));
        verify(expenseRepository, never()).save(any(Expense.class));
    }

    @Test
    @DisplayName("Should skip existing Ramesh account but create missing Suresh account safely")
    void testPartialAccountExistence() {
        when(userRepository.existsByEmail(DemoDataInitializer.RAMESH_EMAIL)).thenReturn(true);
        when(userRepository.existsByEmail(DemoDataInitializer.SURESH_EMAIL)).thenReturn(false);
        when(passwordEncoder.encode(DemoDataInitializer.DEMO_PASSWORD)).thenReturn("$2a$10$sureshHash");

        User mockSuresh = new User(DemoDataInitializer.SURESH_EMAIL, "$2a$10$sureshHash", "Suresh Verma", "Verma Daily Needs", "+91 98111 22334", "en");
        mockSuresh.setId(202L);
        when(userRepository.save(any(User.class))).thenReturn(mockSuresh);

        demoDataInitializer.run();

        // Exactly 1 user saved (Suresh), Ramesh skipped
        verify(userRepository, times(1)).save(any(User.class));
        verify(passwordEncoder, times(1)).encode(DemoDataInitializer.DEMO_PASSWORD);
    }

    @Test
    @DisplayName("Bean should NOT be loaded when dukaanvoice.demo-data.enabled is false or missing")
    void testBeanNotLoadedWhenPropertyDisabledOrMissing() {
        // Missing property (default)
        contextRunner.run(context ->
                assertFalse(context.containsBean("demoDataInitializer"))
        );

        // Explicitly false
        contextRunner.withPropertyValues("dukaanvoice.demo-data.enabled=false")
                .run(context ->
                        assertFalse(context.containsBean("demoDataInitializer"))
                );
    }

    @Test
    @DisplayName("Bean SHOULD be loaded when dukaanvoice.demo-data.enabled is true")
    void testBeanLoadedWhenPropertyEnabled() {
        contextRunner
                .withPropertyValues("dukaanvoice.demo-data.enabled=true")
                .withBean(UserRepository.class, () -> userRepository)
                .withBean(CategoryRepository.class, () -> categoryRepository)
                .withBean(CustomerRepository.class, () -> customerRepository)
                .withBean(LedgerEntryRepository.class, () -> ledgerEntryRepository)
                .withBean(ExpenseRepository.class, () -> expenseRepository)
                .withBean(PasswordEncoder.class, () -> passwordEncoder)
                .run(context ->
                        assertTrue(context.containsBean("demoDataInitializer"))
                );
    }
}
