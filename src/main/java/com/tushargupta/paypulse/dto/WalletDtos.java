package com.tushargupta.paypulse.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class WalletDtos {

    private WalletDtos() {}

    public record CreateWalletRequest(
            @NotBlank
            @Pattern(regexp = "^(INR|USD|EUR|GBP)$", message = "Supported currencies: INR, USD, EUR, GBP")
            String currency
    ) {}

    public record WalletResponse(
            Long id,
            String walletNumber,
            String currency,
            BigDecimal balance,
            String status,
            Instant createdAt
    ) {}

    public record TopUpRequest(
            @NotBlank String walletNumber,
            @NotNull @DecimalMin(value = "1.00", message = "Minimum top-up is 1.00") BigDecimal amount,
            @NotBlank @Size(max = 100) String idempotencyKey,
            @Size(max = 255) String description
    ) {}

    public record TransferRequest(
            @NotBlank String sourceWalletNumber,
            @NotBlank String targetWalletNumber,
            @NotNull @DecimalMin(value = "0.01", message = "Amount must be positive") BigDecimal amount,
            @NotBlank @Size(max = 100) String idempotencyKey,
            @Size(max = 255) String description
    ) {}

    public record MerchantPaymentRequest(
            @NotBlank String sourceWalletNumber,
            @NotBlank String merchantCode,
            @NotNull @DecimalMin(value = "1.00", message = "Minimum payment is 1.00") BigDecimal amount,
            @NotBlank @Size(max = 100) String idempotencyKey,
            @Size(max = 255) String description
    ) {}

    public record TransactionResponse(
            String referenceId,
            String idempotencyKey,
            String txType,
            String sourceWalletNumber,
            String targetWalletNumber,
            BigDecimal amount,
            String sourceCurrency,
            BigDecimal convertedAmount,
            String targetCurrency,
            BigDecimal exchangeRate,
            String status,
            String description,
            Instant createdAt
    ) {}

    public record LedgerEntryResponse(
            Long id,
            String referenceId,
            String txType,
            String entryType,
            BigDecimal amount,
            BigDecimal balanceAfter,
            String description,
            Instant createdAt
    ) {}

    public record AnalyticsSummaryResponse(
            BigDecimal totalOutgoing,
            List<TypeVolume> breakdown
    ) {
        public record TypeVolume(String txType, long count, BigDecimal totalAmount) {}
    }

    public record MerchantInfoResponse(
            String merchantCode,
            String merchantName,
            String callbackUrl
    ) {}

    public record WebhookDeliveryResponse(
            Long id,
            String referenceId,
            String merchantCode,
            Integer httpStatus,
            int attemptCount,
            String deliveryStatus,
            String responseSummary,
            Instant createdAt
    ) {}
}
