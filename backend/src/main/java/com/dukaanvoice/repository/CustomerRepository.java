package com.dukaanvoice.repository;

import com.dukaanvoice.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    List<Customer> findByUserIdOrderByNameAsc(Long userId);

    List<Customer> findByUserIdAndArchivedFalseOrderByNameAsc(Long userId);

    Optional<Customer> findByIdAndUserId(Long id, Long userId);

    Optional<Customer> findByIdAndUserIdAndArchivedFalse(Long id, Long userId);

    boolean existsByIdAndUserId(Long id, Long userId);

    long countByUserId(Long userId);

    long countByUserIdAndArchivedFalse(Long userId);

    @Query("SELECT c FROM Customer c WHERE c.user.id = :userId AND c.archived = false AND " +
           "(LOWER(c.name) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "c.phoneNumber LIKE CONCAT('%', :keyword, '%')) ORDER BY c.name ASC")
    List<Customer> searchByUserIdAndKeyword(@Param("userId") Long userId, @Param("keyword") String keyword);
}
