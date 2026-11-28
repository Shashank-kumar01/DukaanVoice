package com.dukaanvoice.repository;

import com.dukaanvoice.entity.LedgerEntry;
import com.dukaanvoice.entity.LedgerEntryType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    List<LedgerEntry> findByUserIdAndCustomerIdOrderByTransactionDateDesc(Long userId, Long customerId);

    List<LedgerEntry> findTop10ByUserIdOrderByTransactionDateDesc(Long userId);

    Optional<LedgerEntry> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);

    @Query("SELECT COALESCE(SUM(l.amount), 0) FROM LedgerEntry l WHERE l.user.id = :userId AND l.customer.id = :customerId AND l.entryType = :entryType")
    BigDecimal sumAmountByUserIdAndCustomerIdAndEntryType(@Param("userId") Long userId,
                                                          @Param("customerId") Long customerId,
                                                          @Param("entryType") LedgerEntryType entryType);

    @Query("SELECT COALESCE(SUM(l.amount), 0) FROM LedgerEntry l WHERE l.user.id = :userId AND l.entryType = :entryType")
    BigDecimal sumAmountByUserIdAndEntryType(@Param("userId") Long userId,
                                             @Param("entryType") LedgerEntryType entryType);

    @Query("SELECT COALESCE(SUM(l.amount), 0) FROM LedgerEntry l WHERE l.user.id = :userId AND l.entryType = :entryType " +
           "AND l.transactionDate >= :startDateTime AND l.transactionDate <= :endDateTime")
    BigDecimal sumAmountByUserIdAndEntryTypeAndDateBetween(@Param("userId") Long userId,
                                                           @Param("entryType") LedgerEntryType entryType,
                                                           @Param("startDateTime") LocalDateTime startDateTime,
                                                           @Param("endDateTime") LocalDateTime endDateTime);

    @Query("SELECT COUNT(l) FROM LedgerEntry l WHERE l.user.id = :userId AND l.entryType = :entryType " +
           "AND l.transactionDate >= :startDateTime AND l.transactionDate <= :endDateTime")
    long countByUserIdAndEntryTypeAndDateBetween(@Param("userId") Long userId,
                                                 @Param("entryType") LedgerEntryType entryType,
                                                 @Param("startDateTime") LocalDateTime startDateTime,
                                                 @Param("endDateTime") LocalDateTime endDateTime);

    @Query("SELECT COUNT(DISTINCT l.customer.id) FROM LedgerEntry l WHERE l.user.id = :userId " +
           "AND l.transactionDate >= :startDateTime AND l.transactionDate <= :endDateTime")
    long countDistinctCustomersByUserIdAndDateBetween(@Param("userId") Long userId,
                                                      @Param("startDateTime") LocalDateTime startDateTime,
                                                      @Param("endDateTime") LocalDateTime endDateTime);

    @Query("SELECT COUNT(DISTINCT l.customer.id) FROM LedgerEntry l WHERE l.user.id = :userId " +
           "AND l.entryType = :entryType AND l.transactionDate >= :startDateTime AND l.transactionDate <= :endDateTime")
    long countDistinctCustomersByUserIdAndEntryTypeAndDateBetween(@Param("userId") Long userId,
                                                                  @Param("entryType") LedgerEntryType entryType,
                                                                  @Param("startDateTime") LocalDateTime startDateTime,
                                                                  @Param("endDateTime") LocalDateTime endDateTime);

    @Query("SELECT l.customer.id AS customerId, " +
           "SUM(CASE WHEN l.entryType = com.dukaanvoice.entity.LedgerEntryType.CREDIT_GIVEN THEN l.amount ELSE 0 END) AS totalCredit, " +
           "SUM(CASE WHEN l.entryType = com.dukaanvoice.entity.LedgerEntryType.PAYMENT_RECEIVED THEN l.amount ELSE 0 END) AS totalPayment, " +
           "COUNT(l.id) AS entryCount, " +
           "MAX(l.transactionDate) AS lastTransaction " +
           "FROM LedgerEntry l WHERE l.user.id = :userId GROUP BY l.customer.id")
    List<CustomerBalanceProjection> findCustomerBalancesByUserId(@Param("userId") Long userId);

    @Query("SELECT " +
           "SUM(CASE WHEN l.entryType = com.dukaanvoice.entity.LedgerEntryType.CREDIT_GIVEN THEN l.amount ELSE 0 END) AS totalCredit, " +
           "SUM(CASE WHEN l.entryType = com.dukaanvoice.entity.LedgerEntryType.PAYMENT_RECEIVED THEN l.amount ELSE 0 END) AS totalPayment, " +
           "COUNT(l.id) AS entryCount, " +
           "MAX(l.transactionDate) AS lastTransaction " +
           "FROM LedgerEntry l WHERE l.user.id = :userId AND l.customer.id = :customerId")
    SingleCustomerBalanceProjection findBalanceByUserIdAndCustomerId(@Param("userId") Long userId,
                                                                     @Param("customerId") Long customerId);
}
