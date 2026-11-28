package com.dukaanvoice.dto.voice;

/**
 * Result status of the voice interpretation and customer resolution process.
 */
public enum VoiceStatus {
    SUCCESS,              // Intent recognized and all required entities (customer, amount) resolved
    AMBIGUOUS_CUSTOMER,   // Spoken customer name matched multiple registered customers
    CUSTOMER_NOT_FOUND,   // Spoken customer name did not match any registered customer
    MISSING_CUSTOMER,     // Transaction intent requires a customer, but none was recognized
    MISSING_AMOUNT,       // Transaction intent requires an amount, but none was recognized
    AMBIGUOUS_INTENT,     // Transaction intent is ambiguous between credit and payment (user must choose)
    UNSUPPORTED_INTENT,   // Intent could not be mapped to any business action
    CONFIG_ERROR,         // Gemini API key or backend service configuration missing
    ERROR                 // Unexpected exception during processing
}
