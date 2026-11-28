package com.dukaanvoice.exception;

public class GeminiQuotaExhaustedException extends RuntimeException {
    public GeminiQuotaExhaustedException(String message) {
        super(message);
    }
}
