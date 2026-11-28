package com.dukaanvoice.controller;

import com.dukaanvoice.dto.LedgerEntryCreateRequest;
import com.dukaanvoice.dto.LedgerEntryResponse;
import com.dukaanvoice.repository.SingleCustomerBalanceProjection;
import com.dukaanvoice.service.LedgerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/ledger")
public class LedgerController {

    private final LedgerService ledgerService;

    public LedgerController(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @PostMapping("/entries")
    public ResponseEntity<LedgerEntryResponse> createLedgerEntry(@Valid @RequestBody LedgerEntryCreateRequest request) {
        LedgerEntryResponse response = ledgerService.createLedgerEntry(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/customers/{customerId}/entries")
    public ResponseEntity<List<LedgerEntryResponse>> getCustomerLedgerHistory(
            @PathVariable("customerId") Long customerId) {
        List<LedgerEntryResponse> entries = ledgerService.getCustomerLedgerHistory(customerId);
        return ResponseEntity.ok(entries);
    }

    @GetMapping("/customers/{customerId}/balance")
    public ResponseEntity<SingleCustomerBalanceProjection> getCustomerBalance(
            @PathVariable("customerId") Long customerId) {
        SingleCustomerBalanceProjection balance = ledgerService.getCustomerBalance(customerId);
        return ResponseEntity.ok(balance);
    }
}
