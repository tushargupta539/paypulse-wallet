package com.tushargupta.paypulse.controller;

import com.tushargupta.paypulse.domain.entity.User;
import com.tushargupta.paypulse.dto.WalletDtos.MerchantInfoResponse;
import com.tushargupta.paypulse.dto.WalletDtos.WebhookDeliveryResponse;
import com.tushargupta.paypulse.integration.CurrencyRateClient;
import com.tushargupta.paypulse.integration.CurrencyRateClient.FxQuote;
import com.tushargupta.paypulse.repository.MerchantWebhookRepository;
import com.tushargupta.paypulse.repository.WebhookDeliveryRepository;
import com.tushargupta.paypulse.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Integrations", description = "Third-party FX quotes, merchant endpoints, and webhook delivery logs")
public class IntegrationController {

    private final CurrencyRateClient currencyRateClient;
    private final MerchantWebhookRepository merchantWebhookRepository;
    private final WebhookDeliveryRepository webhookDeliveryRepository;
    private final AuthService authService;

    public IntegrationController(
            CurrencyRateClient currencyRateClient,
            MerchantWebhookRepository merchantWebhookRepository,
            WebhookDeliveryRepository webhookDeliveryRepository,
            AuthService authService) {
        this.currencyRateClient = currencyRateClient;
        this.merchantWebhookRepository = merchantWebhookRepository;
        this.webhookDeliveryRepository = webhookDeliveryRepository;
        this.authService = authService;
    }

    @GetMapping("/fx/rate")
    @Operation(summary = "Fetch live FX rate from Frankfurter third-party API (with fallback)")
    public ResponseEntity<FxQuote> getFxRate(
            @RequestParam(defaultValue = "INR") String from,
            @RequestParam(defaultValue = "USD") String to) {
        return ResponseEntity.ok(currencyRateClient.getExchangeRate(from, to));
    }

    @GetMapping("/merchants")
    @Operation(summary = "List active registered merchants for payments")
    public ResponseEntity<List<MerchantInfoResponse>> listMerchants() {
        List<MerchantInfoResponse> merchants = merchantWebhookRepository.findByActiveTrueOrderByMerchantNameAsc()
                .stream()
                .map(m -> new MerchantInfoResponse(m.getMerchantCode(), m.getMerchantName(), m.getCallbackUrl()))
                .toList();
        return ResponseEntity.ok(merchants);
    }

    @GetMapping("/merchants/webhooks/deliveries")
    @Operation(summary = "List third-party webhook callback delivery logs for user's merchant payments")
    public ResponseEntity<List<WebhookDeliveryResponse>> listWebhookDeliveries(Authentication auth) {
        User user = authService.getUserByEmail(auth.getName());
        List<WebhookDeliveryResponse> logs = webhookDeliveryRepository.findRecentByUserId(user.getId())
                .stream()
                .map(d -> new WebhookDeliveryResponse(
                        d.getId(),
                        d.getTransaction().getReferenceId(),
                        d.getWebhook().getMerchantCode(),
                        d.getHttpStatus(),
                        d.getAttemptCount(),
                        d.getDeliveryStatus(),
                        d.getResponseSummary(),
                        d.getCreatedAt()
                ))
                .toList();
        return ResponseEntity.ok(logs);
    }
}
