package com.dukaanvoice.dto.voice;

/**
 * Supported intents interpreted from spoken voice commands.
 */
public enum VoiceIntent {
    RECORD_CREDIT,              // Shopkeeper gave goods on udhaar / credit
    RECORD_PAYMENT,             // Shopkeeper received jama / payment
    RECORD_EXPENSE,             // Daily shop operational expense
    VIEW_CUSTOMER,              // Read-only ledger / balance inquiry (legacy)
    AMBIGUOUS_INTENT,           // Transaction intent is ambiguous between credit and payment (e.g. 'Ramesh ko diya')

    // Phase 3: Conversational Business Intelligence (Read-Only)
    TODAY_CREDIT_SUMMARY,       // Today's total credit given inquiry
    TODAY_PAYMENT_SUMMARY,      // Today's total payments/jama received inquiry
    TODAY_EXPENSE_SUMMARY,      // Today's total shop expenses inquiry
    DAILY_BUSINESS_SUMMARY,     // Today's full business summary (credit, payment, expense, net cash movement)
    CUSTOMER_BALANCE,           // Customer outstanding balance inquiry
    TOP_OUTSTANDING_CUSTOMERS,  // Highest pending debtors inquiry
    RECENT_TRANSACTIONS,        // Recent transaction log inquiry

    UNKNOWN                     // Unsupported or unrecognizable command
}
