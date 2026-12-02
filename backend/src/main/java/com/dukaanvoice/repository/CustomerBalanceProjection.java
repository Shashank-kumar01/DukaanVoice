package com.dukaanvoice.repository;

import java.math.BigDecimal;
import java.time.Instant;

public interface CustomerBalanceProjection {
    Long getCustomerId();
    BigDecimal getTotalCredit();
    BigDecimal getTotalPayment();
    Long getEntryCount();
    Instant getLastTransaction();
}
