package com.dukaanvoice.service;

import com.dukaanvoice.dto.LedgerEntryCreateRequest;
import com.dukaanvoice.dto.LedgerEntryResponse;
import com.dukaanvoice.entity.Customer;
import com.dukaanvoice.entity.LedgerEntry;
import com.dukaanvoice.entity.User;
import com.dukaanvoice.exception.InvalidTransactionException;
import com.dukaanvoice.exception.ResourceNotFoundException;
import com.dukaanvoice.repository.CustomerRepository;
import com.dukaanvoice.repository.LedgerEntryRepository;
import com.dukaanvoice.repository.SingleCustomerBalanceProjection;
import com.dukaanvoice.security.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class LedgerServiceImpl implements LedgerService {

    private static final Logger log = LoggerFactory.getLogger(LedgerServiceImpl.class);

    private final LedgerEntryRepository ledgerEntryRepository;
    private final CustomerRepository customerRepository;
    private final SecurityUtils securityUtils;

    public LedgerServiceImpl(LedgerEntryRepository ledgerEntryRepository,
                             CustomerRepository customerRepository,
                             SecurityUtils securityUtils) {
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.customerRepository = customerRepository;
        this.securityUtils = securityUtils;
    }

    @Override
    @Transactional
    public LedgerEntryResponse createLedgerEntry(LedgerEntryCreateRequest request) {
        User currentUser = securityUtils.getCurrentUser();
        Long userId = currentUser.getId();

        // 1. Validate amount
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidTransactionException("Transaction amount must be strictly positive and greater than zero.");
        }

        // 2. Validate customer ownership and active status
        Customer customer = customerRepository.findByIdAndUserId(request.getCustomerId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with ID: " + request.getCustomerId()));

        if (customer.isArchived()) {
            throw new InvalidTransactionException("Cannot record new transactions for an archived customer: " + customer.getName());
        }

        // 3. Idempotency handling
        if (StringUtils.hasText(request.getIdempotencyKey())) {
            Optional<LedgerEntry> existing = ledgerEntryRepository.findByUserIdAndIdempotencyKey(userId, request.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                log.info("Duplicate ledger transaction detected with idempotency key '{}' for user {}. Returning existing record {}.",
                        request.getIdempotencyKey(), userId, existing.get().getId());
                return mapToResponse(existing.get());
            }
        }

        // 4. Create and save entry
        LocalDateTime txDate = request.getTransactionDate() != null ? request.getTransactionDate() : LocalDateTime.now();

        LedgerEntry entry = new LedgerEntry(
                currentUser,
                customer,
                request.getEntryType(),
                request.getAmount(),
                request.getNotes() != null ? request.getNotes().trim() : null,
                txDate,
                StringUtils.hasText(request.getIdempotencyKey()) ? request.getIdempotencyKey().trim() : null
        );

        LedgerEntry saved = ledgerEntryRepository.save(entry);
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LedgerEntryResponse> getCustomerLedgerHistory(Long customerId) {
        Long userId = securityUtils.getCurrentUserId();

        // Verify customer ownership
        if (!customerRepository.existsByIdAndUserId(customerId, userId)) {
            throw new ResourceNotFoundException("Customer not found with ID: " + customerId);
        }

        List<LedgerEntry> entries = ledgerEntryRepository.findByUserIdAndCustomerIdOrderByTransactionDateDesc(userId, customerId);
        return entries.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public SingleCustomerBalanceProjection getCustomerBalance(Long customerId) {
        Long userId = securityUtils.getCurrentUserId();
        if (!customerRepository.existsByIdAndUserId(customerId, userId)) {
            throw new ResourceNotFoundException("Customer not found with ID: " + customerId);
        }
        return ledgerEntryRepository.findBalanceByUserIdAndCustomerId(userId, customerId);
    }

    private LedgerEntryResponse mapToResponse(LedgerEntry entry) {
        return new LedgerEntryResponse(
                entry.getId(),
                entry.getCustomer().getId(),
                entry.getCustomer().getName(),
                entry.getEntryType(),
                entry.getAmount(),
                entry.getNotes(),
                entry.getTransactionDate(),
                entry.getIdempotencyKey(),
                entry.getCreatedAt()
        );
    }
}
