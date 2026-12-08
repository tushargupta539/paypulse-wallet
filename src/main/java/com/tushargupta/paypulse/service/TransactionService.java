package com.tushargupta.paypulse.service;

import com.tushargupta.paypulse.domain.entity.TransactionRecord;
import com.tushargupta.paypulse.domain.entity.User;
import com.tushargupta.paypulse.domain.enums.TransactionType;
import com.tushargupta.paypulse.dto.WalletDtos.AnalyticsSummaryResponse;
import com.tushargupta.paypulse.dto.WalletDtos.MerchantPaymentRequest;
import com.tushargupta.paypulse.dto.WalletDtos.TopUpRequest;
import com.tushargupta.paypulse.dto.WalletDtos.TransactionResponse;
import com.tushargupta.paypulse.dto.WalletDtos.TransferRequest;
import com.tushargupta.paypulse.exception.PayPulseException;
import com.tushargupta.paypulse.repository.TransactionRepository;
import com.tushargupta.paypulse.service.strategy.TransactionCommand;
import com.tushargupta.paypulse.service.strategy.TransactionProcessor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final Map<TransactionType, TransactionProcessor> processorRegistry;

    public TransactionService(
            TransactionRepository transactionRepository,
            List<TransactionProcessor> processors) {
        this.transactionRepository = transactionRepository;
        this.processorRegistry = new EnumMap<>(TransactionType.class);
        for (TransactionProcessor processor : processors) {
            this.processorRegistry.put(processor.supportedType(), processor);
        }
    }

    @Transactional
    public TransactionResponse topUp(User actor, TopUpRequest req) {
        return executeIdempotently(new TransactionCommand(
                TransactionType.TOPUP,
                actor,
                null,
                req.walletNumber().trim(),
                null,
                req.amount(),
                req.idempotencyKey().trim(),
                req.description()
        ));
    }

    @Transactional
    public TransactionResponse transfer(User actor, TransferRequest req) {
        return executeIdempotently(new TransactionCommand(
                TransactionType.P2P_TRANSFER,
                actor,
                req.sourceWalletNumber().trim(),
                req.targetWalletNumber().trim(),
                null,
                req.amount(),
                req.idempotencyKey().trim(),
                req.description()
        ));
    }

    @Transactional
    public TransactionResponse payMerchant(User actor, MerchantPaymentRequest req) {
        return executeIdempotently(new TransactionCommand(
                TransactionType.MERCHANT_PAY,
                actor,
                req.sourceWalletNumber().trim(),
                null,
                req.merchantCode().trim(),
                req.amount(),
                req.idempotencyKey().trim(),
                req.description()
        ));
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> listUserTransactions(User user, Pageable pageable) {
        return transactionRepository.findUserTransactions(user.getId(), pageable)
                .map(TransactionService::toDto);
    }

    @Transactional(readOnly = true)
    public AnalyticsSummaryResponse getUserAnalytics(User user) {
        BigDecimal totalOutgoing = transactionRepository.sumTotalOutgoingByUser(user.getId());
        List<AnalyticsSummaryResponse.TypeVolume> breakdown = transactionRepository
                .summarizeUserVolumeByType(user.getId())
                .stream()
                .map(row -> new AnalyticsSummaryResponse.TypeVolume(
                        row[0].toString(),
                        ((Number) row[1]).longValue(),
                        (BigDecimal) row[2]
                ))
                .toList();
        return new AnalyticsSummaryResponse(totalOutgoing, breakdown);
    }

    private TransactionResponse executeIdempotently(TransactionCommand command) {
        Optional<TransactionRecord> existing = transactionRepository.findByIdempotencyKey(command.idempotencyKey());
        if (existing.isPresent()) {
            return toDto(existing.get());
        }

        TransactionProcessor processor = processorRegistry.get(command.type());
        if (processor == null) {
            throw new PayPulseException(HttpStatus.BAD_REQUEST, "UNSUPPORTED_TX_TYPE",
                    "Unsupported transaction type: " + command.type());
        }
        return toDto(processor.process(command));
    }

    public static TransactionResponse toDto(TransactionRecord tx) {
        return new TransactionResponse(
                tx.getReferenceId(),
                tx.getIdempotencyKey(),
                tx.getTxType().name(),
                tx.getSourceWallet() != null ? tx.getSourceWallet().getWalletNumber() : null,
                tx.getTargetWallet() != null ? tx.getTargetWallet().getWalletNumber() : null,
                tx.getAmount(),
                tx.getSourceCurrency(),
                tx.getConvertedAmount(),
                tx.getTargetCurrency(),
                tx.getExchangeRate(),
                tx.getStatus().name(),
                tx.getDescription(),
                tx.getCreatedAt()
        );
    }
}
