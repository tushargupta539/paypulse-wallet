package com.tushargupta.paypulse.repository;

import com.tushargupta.paypulse.domain.entity.MerchantWebhook;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MerchantWebhookRepository extends JpaRepository<MerchantWebhook, Long> {
    Optional<MerchantWebhook> findByMerchantCodeAndActiveTrue(String merchantCode);
    List<MerchantWebhook> findByActiveTrueOrderByMerchantNameAsc();
}
