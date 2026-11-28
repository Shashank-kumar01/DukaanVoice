package com.dukaanvoice.service;

import com.dukaanvoice.dto.LedgerEntryCreateRequest;
import com.dukaanvoice.dto.LedgerEntryResponse;
import com.dukaanvoice.repository.SingleCustomerBalanceProjection;

import java.util.List;

public interface LedgerService {
    LedgerEntryResponse createLedgerEntry(LedgerEntryCreateRequest request);
    List<LedgerEntryResponse> getCustomerLedgerHistory(Long customerId);
    SingleCustomerBalanceProjection getCustomerBalance(Long customerId);
}
