package com.dukaanvoice.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface CustomerBalanceProjection {
    Long getCustomerId();
    BigDecimal getTotalCredit();
    BigDecimal getTotalPayment();
    Long getEntryCount();
    LocalDateTime getLastTransaction();
}
