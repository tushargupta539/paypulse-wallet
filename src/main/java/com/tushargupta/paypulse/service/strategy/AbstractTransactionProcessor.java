package com.tushargupta.paypulse.service.strategy;

import com.tushargupta.paypulse.domain.entity.LedgerEntry;
import com.tushargupta.paypulse.domain.entity.TransactionRecord;
import com.tushargupta.paypulse.domain.entity.User;
import com.tushargupta.paypulse.domain.entity.Wallet;
import com.tushargupta.paypulse.domain.enums.EntryType;
import com.tushargupta.paypulse.domain.enums.WalletStatus;
import com.tushargupta.paypulse.exception.PayPulseException;
import com.tushargupta.paypulse.repository.LedgerEntryRepository;
import com.tushargupta.paypulse.repository.TransactionRepository;
import com.tushargupta.paypulse.repository.WalletRepository;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Shared base class encapsulating common wallet lock, validation, and ledger-recording logic.
 */
public abstract class AbstractTransactionProcessor implements TransactionProcessor {

    protected final WalletRepository walletRepository;
    protected final TransactionRepository transactionRepository;
    protected final LedgerEntryRepository ledgerEntryRepository;

    protected AbstractTransactionProcessor(
            WalletRepository walletRepository,
            TransactionRepository transactionRepository,
            LedgerEntryRepository ledgerEntryRepository) {
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    protected Wallet lockWallet(String walletNumber) {
        return walletRepository.findByWalletNumberForUpdate(walletNumber)
                .orElseThrow(() -> new PayPulseException(
                        HttpStatus.NOT_FOUND, "WALLET_NOT_FOUND", "Wallet not found: " + walletNumber));
    }

    protected void assertActiveAndOwned(Wallet wallet, User actor) {
        if (!wallet.getUser().getId().equals(actor.getId())) {
            throw new PayPulseException(HttpStatus.FORBIDDEN, "FORBIDDEN_WALLET",
                    "You are not authorized to debit wallet " + wallet.getWalletNumber());
        }
        assertActive(wallet);
    }

    protected void assertActive(Wallet wallet) {
        if (wallet.getStatus() != WalletStatus.ACTIVE) {
            throw new PayPulseException(HttpStatus.CONFLICT, "WALLET_NOT_ACTIVE",
                    "Wallet is not active: " + wallet.getWalletNumber());
        }
    }

    protected void assertSufficientBalance(Wallet wallet, BigDecimal amount) {
        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new PayPulseException(HttpStatus.UNPROCESSABLE_ENTITY, "INSUFFICIENT_FUNDS",
                    "Insufficient balance in wallet " + wallet.getWalletNumber());
        }
    }

    protected void recordLedgerEntry(TransactionRecord tx, Wallet wallet, EntryType type, BigDecimal amount) {
        LedgerEntry entry = new LedgerEntry();
        entry.setTransaction(tx);
        entry.setWallet(wallet);
        entry.setEntryType(type);
        entry.setAmount(amount);
        entry.setBalanceAfter(wallet.getBalance());
        ledgerEntryRepository.save(entry);
    }

    protected String generateReferenceId() {
        return "TXN-" + UUID.randomUUID().toString().replace("-", "").substring(0, 14).toUpperCase();
    }
}
