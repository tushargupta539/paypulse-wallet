package com.tushargupta.paypulse.service.strategy;

import com.tushargupta.paypulse.domain.entity.TransactionRecord;
import com.tushargupta.paypulse.domain.entity.Wallet;
import com.tushargupta.paypulse.domain.enums.EntryType;
import com.tushargupta.paypulse.domain.enums.TransactionStatus;
import com.tushargupta.paypulse.domain.enums.TransactionType;
import com.tushargupta.paypulse.repository.LedgerEntryRepository;
import com.tushargupta.paypulse.repository.TransactionRepository;
import com.tushargupta.paypulse.repository.WalletRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class TopUpProcessor extends AbstractTransactionProcessor {

    public TopUpProcessor(
            WalletRepository walletRepository,
            TransactionRepository transactionRepository,
            LedgerEntryRepository ledgerEntryRepository) {
        super(walletRepository, transactionRepository, ledgerEntryRepository);
    }

    @Override
    public TransactionType supportedType() {
        return TransactionType.TOPUP;
    }

    @Override
    public TransactionRecord process(TransactionCommand cmd) {
        Wallet target = lockWallet(cmd.targetWalletNumber());
        assertActiveAndOwned(target, cmd.actor());

        target.credit(cmd.amount());
        walletRepository.save(target);

        TransactionRecord tx = new TransactionRecord();
        tx.setReferenceId(generateReferenceId());
        tx.setIdempotencyKey(cmd.idempotencyKey());
        tx.setTargetWallet(target);
        tx.setTxType(TransactionType.TOPUP);
        tx.setAmount(cmd.amount());
        tx.setSourceCurrency(target.getCurrency());
        tx.setConvertedAmount(cmd.amount());
        tx.setTargetCurrency(target.getCurrency());
        tx.setExchangeRate(BigDecimal.ONE);
        tx.setStatus(TransactionStatus.SUCCESS);
        tx.setDescription(cmd.description() != null && !cmd.description().isBlank()
                ? cmd.description()
                : "Wallet top-up");
        tx = transactionRepository.save(tx);

        recordLedgerEntry(tx, target, EntryType.CREDIT, cmd.amount());
        return tx;
    }
}
