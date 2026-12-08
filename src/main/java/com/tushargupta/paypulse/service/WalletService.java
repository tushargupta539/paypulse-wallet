package com.tushargupta.paypulse.service;

import com.tushargupta.paypulse.domain.entity.LedgerEntry;
import com.tushargupta.paypulse.domain.entity.User;
import com.tushargupta.paypulse.domain.entity.Wallet;
import com.tushargupta.paypulse.domain.enums.WalletStatus;
import com.tushargupta.paypulse.dto.WalletDtos.CreateWalletRequest;
import com.tushargupta.paypulse.dto.WalletDtos.LedgerEntryResponse;
import com.tushargupta.paypulse.dto.WalletDtos.WalletResponse;
import com.tushargupta.paypulse.exception.PayPulseException;
import com.tushargupta.paypulse.repository.LedgerEntryRepository;
import com.tushargupta.paypulse.repository.WalletRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class WalletService {

    private final WalletRepository walletRepository;
    private final LedgerEntryRepository ledgerEntryRepository;

    public WalletService(WalletRepository walletRepository, LedgerEntryRepository ledgerEntryRepository) {
        this.walletRepository = walletRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    @Transactional
    public WalletResponse createWallet(User owner, CreateWalletRequest request) {
        String currency = request.currency().trim().toUpperCase();
        Wallet wallet = new Wallet();
        wallet.setUser(owner);
        wallet.setCurrency(currency);
        wallet.setBalance(BigDecimal.ZERO);
        wallet.setStatus(WalletStatus.ACTIVE);
        wallet.setWalletNumber(AuthService.generateWalletNumber(currency));
        wallet = walletRepository.save(wallet);
        return toResponse(wallet);
    }

    @Transactional(readOnly = true)
    public List<WalletResponse> listUserWallets(User owner) {
        return walletRepository.findByUserIdOrderByCreatedAtDesc(owner.getId())
                .stream()
                .map(WalletService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<LedgerEntryResponse> getWalletStatement(User owner, String walletNumber, Pageable pageable) {
        Wallet wallet = walletRepository.findByWalletNumber(walletNumber)
                .orElseThrow(() -> new PayPulseException(HttpStatus.NOT_FOUND, "WALLET_NOT_FOUND", "Wallet not found"));
        if (!wallet.getUser().getId().equals(owner.getId())) {
            throw new PayPulseException(HttpStatus.FORBIDDEN, "FORBIDDEN_WALLET", "You do not own this wallet");
        }
        return ledgerEntryRepository.findStatementByWalletNumber(walletNumber, pageable)
                .map(WalletService::toLedgerDto);
    }

    public static WalletResponse toResponse(Wallet w) {
        return new WalletResponse(
                w.getId(),
                w.getWalletNumber(),
                w.getCurrency(),
                w.getBalance(),
                w.getStatus().name(),
                w.getCreatedAt()
        );
    }

    private static LedgerEntryResponse toLedgerDto(LedgerEntry le) {
        return new LedgerEntryResponse(
                le.getId(),
                le.getTransaction().getReferenceId(),
                le.getTransaction().getTxType().name(),
                le.getEntryType().name(),
                le.getAmount(),
                le.getBalanceAfter(),
                le.getTransaction().getDescription(),
                le.getCreatedAt()
        );
    }
}
