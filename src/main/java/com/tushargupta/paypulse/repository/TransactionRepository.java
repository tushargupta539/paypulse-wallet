package com.tushargupta.paypulse.repository;

import com.tushargupta.paypulse.domain.entity.TransactionRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<TransactionRecord, Long> {

    Optional<TransactionRecord> findByIdempotencyKey(String idempotencyKey);

    Optional<TransactionRecord> findByReferenceId(String referenceId);

    @Query(
            value = """
                    SELECT t FROM TransactionRecord t
                    LEFT JOIN FETCH t.sourceWallet sw
                    LEFT JOIN FETCH t.targetWallet tw
                    WHERE (sw IS NOT NULL AND sw.user.id = :userId)
                       OR (tw IS NOT NULL AND tw.user.id = :userId)
                    ORDER BY t.createdAt DESC
                    """,
            countQuery = """
                    SELECT COUNT(t) FROM TransactionRecord t
                    LEFT JOIN t.sourceWallet sw
                    LEFT JOIN t.targetWallet tw
                    WHERE (sw IS NOT NULL AND sw.user.id = :userId)
                       OR (tw IS NOT NULL AND tw.user.id = :userId)
                    """
    )
    Page<TransactionRecord> findUserTransactions(@Param("userId") Long userId, Pageable pageable);

    @Query("""
            SELECT t.txType, COUNT(t), COALESCE(SUM(t.amount), 0)
            FROM TransactionRecord t
            WHERE t.status = com.tushargupta.paypulse.domain.enums.TransactionStatus.SUCCESS
              AND ((t.sourceWallet IS NOT NULL AND t.sourceWallet.user.id = :userId)
                OR (t.targetWallet IS NOT NULL AND t.targetWallet.user.id = :userId))
            GROUP BY t.txType
            """)
    List<Object[]> summarizeUserVolumeByType(@Param("userId") Long userId);

    @Query("""
            SELECT COALESCE(SUM(t.amount), 0)
            FROM TransactionRecord t
            WHERE t.status = com.tushargupta.paypulse.domain.enums.TransactionStatus.SUCCESS
              AND t.sourceWallet IS NOT NULL
              AND t.sourceWallet.user.id = :userId
            """)
    BigDecimal sumTotalOutgoingByUser(@Param("userId") Long userId);
}
