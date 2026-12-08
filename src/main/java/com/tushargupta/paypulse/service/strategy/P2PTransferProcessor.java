package com.tushargupta.paypulse.service.strategy;

import com.tushargupta.paypulse.domain.entity.TransactionRecord;
import com.tushargupta.paypulse.domain.entity.Wallet;
import com.tushargupta.paypulse.domain.enums.EntryType;
import com.tushargupta.paypulse.domain.enums.TransactionStatus;
import com.tushargupta.paypulse.domain.enums.TransactionType;
import com.tushargupta.paypulse.exception.PayPulseException;
import com.tushargupta.paypulse.integration.CurrencyRateClient;
import com.tushargupta.paypulse.repository.LedgerEntryRepository;
import com.tushargupta.paypulse.repository.TransactionRepository;
import com.tushargupta.paypulse.repository.WalletRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Executes deadlock-safe P2P wallet transfers with live FX conversion and double-entry ledger entries.
 */
@Component
public class P2PTransferProcessor extends AbstractTransactionProcessor {

    private final CurrencyRateClient currencyRateClient;

    public P2PTransferProcessor(
            WalletRepository walletRepository,
            TransactionRepository transactionRepository,
            LedgerEntryRepository ledgerEntryRepository,
            CurrencyRateClient currencyRateClient) {
        super(walletRepository, transactionRepository, ledgerEntryRepository);
        this.currencyRateClient = currencyRateClient;
    }

    @Override
    public TransactionType supportedType() {
        return TransactionType.P2P_TRANSFER;
    }

    @Override
    public TransactionRecord process(TransactionCommand cmd) {
        String sourceNum = cmd.sourceWalletNumber().trim();
        String targetNum = cmd.targetWalletNumber().trim();
        if (sourceNum.equals(targetNum)) {
            throw new PayPulseException(HttpStatus.BAD_REQUEST, "SELF_TRANSFER",
                    "Source and target wallets must be different");
        }

        // Lock wallets in deterministic lexical order to prevent SQL deadlocks under concurrent transfers
        Wallet firstLock = lockWallet(sourceNum.compareTo(targetNum) < 0 ? sourceNum : targetNum);
        Wallet secondLock = lockWallet(sourceNum.compareTo(targetNum) < 0 ? targetNum : sourceNum);

        Wallet source = firstLock.getWalletNumber().equals(sourceNum) ? firstLock : secondLock;
        Wallet target = firstLock.getWalletNumber().equals(targetNum) ? firstLock : secondLock;

        assertActiveAndOwned(source, cmd.actor());
        assertActive(target);
        assertSufficientBalance(source, cmd.amount());

        CurrencyRateClient.FxQuote quote = currencyRateClient.getExchangeRate(
                source.getCurrency(), target.getCurrency());
        BigDecimal convertedAmount = cmd.amount()
                .multiply(quote.rate())
                .setScale(4, RoundingMode.HALF_UP);

        source.debit(cmd.amount());
        target.credit(convertedAmount);
        walletRepository.save(source);
        walletRepository.save(target);

        TransactionRecord tx = new TransactionRecord();
        tx.setReferenceId(generateReferenceId());
        tx.setIdempotencyKey(cmd.idempotencyKey());
        tx.setSourceWallet(source);
        tx.setTargetWallet(target);
        tx.setTxType(TransactionType.P2P_TRANSFER);
        tx.setAmount(cmd.amount());
        tx.setSourceCurrency(source.getCurrency());
        tx.setConvertedAmount(convertedAmount);
        tx.setTargetCurrency(target.getCurrency());
        tx.setExchangeRate(quote.rate());
        tx.setStatus(TransactionStatus.SUCCESS);
        tx.setDescription(cmd.description() != null && !cmd.description().isBlank()
                ? cmd.description()
                : "P2P transfer to " + target.getWalletNumber());
        tx = transactionRepository.save(tx);

        recordLedgerEntry(tx, source, EntryType.DEBIT, cmd.amount());
        recordLedgerEntry(tx, target, EntryType.CREDIT, convertedAmount);
        return tx;
    }
}
