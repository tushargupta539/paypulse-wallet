package com.tushargupta.paypulse.service.strategy;

import com.tushargupta.paypulse.domain.entity.LedgerEntry;
import com.tushargupta.paypulse.domain.entity.TransactionRecord;
import com.tushargupta.paypulse.domain.entity.User;
import com.tushargupta.paypulse.domain.entity.Wallet;
import com.tushargupta.paypulse.domain.enums.TransactionType;
import com.tushargupta.paypulse.domain.enums.WalletStatus;
import com.tushargupta.paypulse.exception.PayPulseException;
import com.tushargupta.paypulse.integration.CurrencyRateClient;
import com.tushargupta.paypulse.repository.LedgerEntryRepository;
import com.tushargupta.paypulse.repository.TransactionRepository;
import com.tushargupta.paypulse.repository.WalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class P2PTransferProcessorTest {

    @Mock
    private WalletRepository walletRepository;
    @Mock
    private TransactionRepository transactionRepository;
    @Mock
    private LedgerEntryRepository ledgerEntryRepository;
    @Mock
    private CurrencyRateClient currencyRateClient;

    private P2PTransferProcessor processor;
    private User actor;
    private Wallet source;
    private Wallet target;

    @BeforeEach
    void setUp() {
        processor = new P2PTransferProcessor(
                walletRepository, transactionRepository, ledgerEntryRepository, currencyRateClient);

        actor = new User();
        actor.setId(1L);
        actor.setEmail("tushar@example.com");

        source = new Wallet();
        source.setWalletNumber("PP-USD-AAA");
        source.setUser(actor);
        source.setCurrency("USD");
        source.setBalance(new BigDecimal("100.0000"));
        source.setStatus(WalletStatus.ACTIVE);

        User receiver = new User();
        receiver.setId(2L);
        target = new Wallet();
        target.setWalletNumber("PP-INR-BBB");
        target.setUser(receiver);
        target.setCurrency("INR");
        target.setBalance(new BigDecimal("500.0000"));
        target.setStatus(WalletStatus.ACTIVE);
    }

    @Test
    void processCrossCurrencyTransferUpdatesBothBalancesAndWritesDoubleEntryLedger() {
        when(walletRepository.findByWalletNumberForUpdate("PP-INR-BBB")).thenReturn(Optional.of(target));
        when(walletRepository.findByWalletNumberForUpdate("PP-USD-AAA")).thenReturn(Optional.of(source));
        when(currencyRateClient.getExchangeRate("USD", "INR"))
                .thenReturn(new CurrencyRateClient.FxQuote("USD", "INR", new BigDecimal("84.000000"), "TEST"));
        when(transactionRepository.save(any(TransactionRecord.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ledgerEntryRepository.save(any(LedgerEntry.class))).thenAnswer(inv -> inv.getArgument(0));

        TransactionCommand cmd = new TransactionCommand(
                TransactionType.P2P_TRANSFER,
                actor,
                "PP-USD-AAA",
                "PP-INR-BBB",
                null,
                new BigDecimal("10.00"),
                "idem-123",
                "Cross-currency remittance"
        );

        TransactionRecord tx = processor.process(cmd);

        assertThat(source.getBalance()).isEqualByComparingTo("90.0000");
        assertThat(target.getBalance()).isEqualByComparingTo("1340.0000");
        assertThat(tx.getConvertedAmount()).isEqualByComparingTo("840.0000");
        verify(ledgerEntryRepository, times(2)).save(any(LedgerEntry.class));
    }

    @Test
    void processRejectsInsufficientBalance() {
        when(walletRepository.findByWalletNumberForUpdate("PP-INR-BBB")).thenReturn(Optional.of(target));
        when(walletRepository.findByWalletNumberForUpdate("PP-USD-AAA")).thenReturn(Optional.of(source));

        TransactionCommand cmd = new TransactionCommand(
                TransactionType.P2P_TRANSFER,
                actor,
                "PP-USD-AAA",
                "PP-INR-BBB",
                null,
                new BigDecimal("500.00"),
                "idem-999",
                "Overspend attempt"
        );

        assertThatThrownBy(() -> processor.process(cmd))
                .isInstanceOf(PayPulseException.class)
                .hasMessageContaining("Insufficient balance");
    }
}
