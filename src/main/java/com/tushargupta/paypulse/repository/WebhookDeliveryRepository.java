package com.tushargupta.paypulse.repository;

import com.tushargupta.paypulse.domain.entity.WebhookDelivery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface WebhookDeliveryRepository extends JpaRepository<WebhookDelivery, Long> {

    @Query("""
            SELECT wd FROM WebhookDelivery wd
            JOIN FETCH wd.webhook wh
            JOIN FETCH wd.transaction tx
            WHERE tx.sourceWallet.user.id = :userId
            ORDER BY wd.createdAt DESC
            """)
    List<WebhookDelivery> findRecentByUserId(@Param("userId") Long userId);
}
