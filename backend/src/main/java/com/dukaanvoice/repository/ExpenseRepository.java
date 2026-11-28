package com.dukaanvoice.repository;

import com.dukaanvoice.entity.Expense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    List<Expense> findByUserIdOrderByExpenseDateDescCreatedAtDesc(Long userId);

    Optional<Expense> findByIdAndUserId(Long id, Long userId);

    Optional<Expense> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);

    List<Expense> findByUserIdAndExpenseDateBetweenOrderByExpenseDateDesc(Long userId, LocalDate start, LocalDate end);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM Expense e WHERE e.user.id = :userId AND e.expenseDate = :expenseDate")
    BigDecimal sumAmountByUserIdAndExpenseDate(@Param("userId") Long userId, @Param("expenseDate") LocalDate expenseDate);

    @Query("SELECT COUNT(e) FROM Expense e WHERE e.user.id = :userId AND e.expenseDate = :expenseDate")
    long countByUserIdAndExpenseDate(@Param("userId") Long userId, @Param("expenseDate") LocalDate expenseDate);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM Expense e WHERE e.user.id = :userId AND e.expenseDate >= :start AND e.expenseDate <= :end")
    BigDecimal sumAmountByUserIdAndExpenseDateBetween(@Param("userId") Long userId,
                                                      @Param("start") LocalDate start,
                                                      @Param("end") LocalDate end);
}
