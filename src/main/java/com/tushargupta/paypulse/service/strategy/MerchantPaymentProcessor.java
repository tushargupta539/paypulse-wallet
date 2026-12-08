package com.tushargupta.paypulse.service.strategy;

import com.tushargupta.paypulse.domain.entity.MerchantWebhook;
import com.tushargupta.paypulse.domain.entity.TransactionRecord;
import com.tushargupta.paypulse.domain.entity.Wallet;
import com.tushargupta.paypulse.domain.enums.EntryType;
import com.tushargupta.paypulse.domain.enums.TransactionStatus;
import com.tushargupta.paypulse.domain.enums.TransactionType;
import com.tushargupta.paypulse.exception.PayPulseException;
import com.tushargupta.paypulse.integration.WebhookDispatcherService;
import com.tushargupta.paypulse.repository.LedgerEntryRepository;
import com.tushargupta.paypulse.repository.MerchantWebhookRepository;
import com.tushargupta.paypulse.repository.TransactionRepository;
import com.tushargupta.paypulse.repository.WalletRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;

/**
 * Executes merchant payments and schedules third-party webhook notifications after DB commit.
 */
@Component
public class MerchantPaymentProcessor extends AbstractTransactionProcessor {

    private final MerchantWebhookRepository merchantWebhookRepository;
    private final WebhookDispatcherService webhookDispatcherService;

    public MerchantPaymentProcessor(
            WalletRepository walletRepository,
            TransactionRepository transactionRepository,
            LedgerEntryRepository ledgerEntryRepository,
            MerchantWebhookRepository merchantWebhookRepository,
            WebhookDispatcherService webhookDispatcherService) {
        super(walletRepository, transactionRepository, ledgerEntryRepository);
        this.merchantWebhookRepository = merchantWebhookRepository;
        this.webhookDispatcherService = webhookDispatcherService;
    }

    @Override
    public TransactionType supportedType() {
        return TransactionType.MERCHANT_PAY;
    }

    @Override
    public TransactionRecord process(TransactionCommand cmd) {
        MerchantWebhook merchant = merchantWebhookRepository
                .findByMerchantCodeAndActiveTrue(cmd.merchantCode().trim().toUpperCase())
                .orElseThrow(() -> new PayPulseException(HttpStatus.NOT_FOUND, "MERCHANT_NOT_FOUND",
                        "Active merchant not found: " + cmd.merchantCode()));

        Wallet source = lockWallet(cmd.sourceWalletNumber().trim());
        assertActiveAndOwned(source, cmd.actor());
        assertSufficientBalance(source, cmd.amount());

        source.debit(cmd.amount());
        walletRepository.save(source);

        TransactionRecord tx = new TransactionRecord();
        tx.setReferenceId(generateReferenceId());
        tx.setIdempotencyKey(cmd.idempotencyKey());
        tx.setSourceWallet(source);
        tx.setTxType(TransactionType.MERCHANT_PAY);
        tx.setAmount(cmd.amount());
        tx.setSourceCurrency(source.getCurrency());
        tx.setConvertedAmount(cmd.amount());
        tx.setTargetCurrency(source.getCurrency());
        tx.setExchangeRate(BigDecimal.ONE);
        tx.setStatus(TransactionStatus.SUCCESS);
        tx.setDescription(cmd.description() != null && !cmd.description().isBlank()
                ? cmd.description()
                : "Payment to " + merchant.getMerchantName());
        tx = transactionRepository.save(tx);

        recordLedgerEntry(tx, source, EntryType.DEBIT, cmd.amount());

        final Long txId = tx.getId();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    webhookDispatcherService.dispatchPaymentNotification(txId, merchant);
                }
            });
        } else {
            webhookDispatcherService.dispatchPaymentNotification(txId, merchant);
        }

        return tx;
    }
}
