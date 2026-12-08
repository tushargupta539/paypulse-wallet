package com.tushargupta.paypulse.repository;

import com.tushargupta.paypulse.domain.entity.LedgerEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    @Query(
            value = """
                    SELECT le FROM LedgerEntry le
                    JOIN FETCH le.transaction t
                    JOIN FETCH le.wallet w
                    WHERE w.walletNumber = :walletNumber
                    ORDER BY le.createdAt DESC, le.id DESC
                    """,
            countQuery = """
                    SELECT COUNT(le) FROM LedgerEntry le
                    JOIN le.wallet w
                    WHERE w.walletNumber = :walletNumber
                    """
    )
    Page<LedgerEntry> findStatementByWalletNumber(@Param("walletNumber") String walletNumber, Pageable pageable);
}
