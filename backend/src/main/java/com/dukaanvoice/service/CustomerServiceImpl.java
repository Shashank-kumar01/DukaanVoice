package com.dukaanvoice.service;

import com.dukaanvoice.config.BusinessTimeConfig;
import com.dukaanvoice.dto.CustomerCreateRequest;
import com.dukaanvoice.dto.CustomerResponse;
import com.dukaanvoice.dto.CustomerSummaryResponse;
import com.dukaanvoice.dto.CustomerUpdateRequest;
import com.dukaanvoice.entity.Customer;
import com.dukaanvoice.entity.User;
import com.dukaanvoice.exception.InvalidTransactionException;
import com.dukaanvoice.exception.ResourceNotFoundException;
import com.dukaanvoice.repository.CustomerBalanceProjection;
import com.dukaanvoice.repository.CustomerRepository;
import com.dukaanvoice.repository.LedgerEntryRepository;
import com.dukaanvoice.repository.SingleCustomerBalanceProjection;
import com.dukaanvoice.security.SecurityUtils;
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
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CustomerServiceImpl implements CustomerService {

    private static final Logger log = LoggerFactory.getLogger(CustomerServiceImpl.class);

    private final CustomerRepository customerRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final SecurityUtils securityUtils;
    private final Clock businessClock;

    public CustomerServiceImpl(CustomerRepository customerRepository,
                               LedgerEntryRepository ledgerEntryRepository,
                               SecurityUtils securityUtils) {
        this(customerRepository, ledgerEntryRepository, securityUtils,
                Clock.system(ZoneId.of(BusinessTimeConfig.DEFAULT_BUSINESS_TIMEZONE)));
    }

    @Autowired
    public CustomerServiceImpl(CustomerRepository customerRepository,
                               LedgerEntryRepository ledgerEntryRepository,
                               SecurityUtils securityUtils,
                               Clock businessClock) {
        this.customerRepository = customerRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.securityUtils = securityUtils;
        this.businessClock = businessClock != null
                ? businessClock
                : Clock.system(ZoneId.of(BusinessTimeConfig.DEFAULT_BUSINESS_TIMEZONE));
    }

    @Override
    @Transactional
    public CustomerResponse createCustomer(CustomerCreateRequest request) {
        User currentUser = securityUtils.getCurrentUser();

        Customer customer = new Customer(
                currentUser,
                request.getName().trim(),
                request.getPhoneNumber() != null ? request.getPhoneNumber().trim() : null,
                request.getAddress() != null ? request.getAddress().trim() : null,
                request.getNotes() != null ? request.getNotes().trim() : null
        );

        Customer savedCustomer = customerRepository.save(customer);
        return mapToCustomerResponse(savedCustomer);
    }

    @Override
    @Transactional
    public CustomerResponse updateCustomer(Long customerId, CustomerUpdateRequest request) {
        Long userId = securityUtils.getCurrentUserId();
        Customer customer = customerRepository.findByIdAndUserId(customerId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with ID: " + customerId));

        if (customer.isArchived()) {
            throw new InvalidTransactionException("Cannot update details of an archived customer: " + customer.getName());
        }

        customer.setName(request.getName().trim());
        customer.setPhoneNumber(request.getPhoneNumber() != null ? request.getPhoneNumber().trim() : null);
        customer.setAddress(request.getAddress() != null ? request.getAddress().trim() : null);
        customer.setNotes(request.getNotes() != null ? request.getNotes().trim() : null);

        Customer updated = customerRepository.save(customer);
        return mapToCustomerResponse(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerSummaryResponse getCustomerDetails(Long customerId) {
        Long userId = securityUtils.getCurrentUserId();
        Customer customer = customerRepository.findByIdAndUserId(customerId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with ID: " + customerId));

        SingleCustomerBalanceProjection balance = ledgerEntryRepository.findBalanceByUserIdAndCustomerId(userId, customerId);

        BigDecimal credit = balance != null && balance.getTotalCredit() != null
                ? balance.getTotalCredit().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal payment = balance != null && balance.getTotalPayment() != null
                ? balance.getTotalPayment().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal outstanding = credit.subtract(payment);
        long count = balance != null && balance.getEntryCount() != null ? balance.getEntryCount() : 0L;
        Instant lastTx = balance != null ? balance.getLastTransaction() : null;

        return new CustomerSummaryResponse(
                customer.getId(),
                customer.getName(),
                customer.getPhoneNumber(),
                customer.getAddress(),
                customer.getNotes(),
                outstanding,
                credit,
                payment,
                count,
                lastTx,
                customer.isArchived(),
                customer.getCreatedAt()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerSummaryResponse> getAllCustomers(String search) {
        Long userId = securityUtils.getCurrentUserId();

        List<Customer> customers;
        if (StringUtils.hasText(search)) {
            customers = customerRepository.searchByUserIdAndKeyword(userId, search.trim());
        } else {
            customers = customerRepository.findByUserIdAndArchivedFalseOrderByNameAsc(userId);
        }

        // Retrieve aggregated balance map for all customers of this user in one query
        List<CustomerBalanceProjection> balances = ledgerEntryRepository.findCustomerBalancesByUserId(userId);
        Map<Long, CustomerBalanceProjection> balanceMap = balances.stream()
                .collect(Collectors.toMap(CustomerBalanceProjection::getCustomerId, b -> b, (b1, b2) -> b1));

        return customers.stream().map(c -> {
            CustomerBalanceProjection b = balanceMap.get(c.getId());
            BigDecimal credit = b != null && b.getTotalCredit() != null
                    ? b.getTotalCredit().setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal payment = b != null && b.getTotalPayment() != null
                    ? b.getTotalPayment().setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal outstanding = credit.subtract(payment);
            long count = b != null && b.getEntryCount() != null ? b.getEntryCount() : 0L;
            Instant lastTx = b != null ? b.getLastTransaction() : null;

            return new CustomerSummaryResponse(
                    c.getId(),
                    c.getName(),
                    c.getPhoneNumber(),
                    c.getAddress(),
                    c.getNotes(),
                    outstanding,
                    credit,
                    payment,
                    count,
                    lastTx,
                    c.isArchived(),
                    c.getCreatedAt()
            );
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void deleteCustomer(Long customerId) {
        Long userId = securityUtils.getCurrentUserId();
        Customer customer = customerRepository.findByIdAndUserId(customerId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with ID: " + customerId));

        if (customer.isArchived()) {
            log.info("Customer {} is already archived for user {}", customerId, userId);
            return;
        }

        customer.setArchived(true);
        customer.setArchivedAt(Instant.now(businessClock));
        customerRepository.save(customer);
        log.info("Customer {} safely archived (soft-deleted) for user {}", customerId, userId);
    }

    private CustomerResponse mapToCustomerResponse(Customer customer) {
        return new CustomerResponse(
                customer.getId(),
                customer.getName(),
                customer.getPhoneNumber(),
                customer.getAddress(),
                customer.getNotes(),
                customer.isArchived(),
                customer.getCreatedAt(),
                customer.getUpdatedAt()
        );
    }
}
