package com.tushargupta.paypulse.integration;

import com.tushargupta.paypulse.domain.entity.MerchantWebhook;
import com.tushargupta.paypulse.domain.entity.TransactionRecord;
import com.tushargupta.paypulse.domain.entity.WebhookDelivery;
import com.tushargupta.paypulse.repository.TransactionRepository;
import com.tushargupta.paypulse.repository.WebhookDeliveryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.Map;

/**
 * Dispatches outbound HTTP payment callbacks to third-party merchant endpoints and persists audit logs.
 */
@Service
public class WebhookDispatcherService {

    private static final Logger log = LoggerFactory.getLogger(WebhookDispatcherService.class);

    private final RestClient restClient;
    private final WebhookDeliveryRepository deliveryRepository;
    private final TransactionRepository transactionRepository;

    public WebhookDispatcherService(
            WebhookDeliveryRepository deliveryRepository,
            TransactionRepository transactionRepository) {
        SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(3000);
        rf.setReadTimeout(3000);
        this.restClient = RestClient.builder().requestFactory(rf).build();
        this.deliveryRepository = deliveryRepository;
        this.transactionRepository = transactionRepository;
    }

    @Async
    public void dispatchPaymentNotification(Long transactionId, MerchantWebhook webhook) {
        TransactionRecord tx = transactionRepository.findById(transactionId).orElse(null);
        if (tx == null) {
            return;
        }

        WebhookDelivery delivery = new WebhookDelivery();
        delivery.setTransaction(tx);
        delivery.setWebhook(webhook);
        delivery.setAttemptCount(1);

        Map<String, Object> payload = Map.of(
                "event", "PAYMENT_SUCCEEDED",
                "referenceId", tx.getReferenceId(),
                "merchantCode", webhook.getMerchantCode(),
                "amount", tx.getAmount(),
                "currency", tx.getSourceCurrency(),
                "timestamp", Instant.now().toString()
        );

        try {
            ResponseEntity<String> res = restClient.post()
                    .uri(webhook.getCallbackUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toEntity(String.class);

            delivery.setHttpStatus(res.getStatusCode().value());
            delivery.setDeliveryStatus("DELIVERED");
            delivery.setResponseSummary("HTTP " + res.getStatusCode().value() + " callback accepted");
        } catch (Exception ex) {
            log.warn("Webhook callback failed for tx={} merchant={}: {}",
                    tx.getReferenceId(), webhook.getMerchantCode(), ex.getMessage());
            delivery.setHttpStatus(503);
            delivery.setDeliveryStatus("FAILED_RETRYABLE");
            String msg = ex.getMessage() == null ? "Timeout/Network error" : ex.getMessage();
            delivery.setResponseSummary(msg.length() > 240 ? msg.substring(0, 240) : msg);
        }

        deliveryRepository.save(delivery);
    }
}
