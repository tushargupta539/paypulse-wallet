package com.tushargupta.paypulse.controller;

import com.tushargupta.paypulse.domain.entity.User;
import com.tushargupta.paypulse.dto.WalletDtos.CreateWalletRequest;
import com.tushargupta.paypulse.dto.WalletDtos.LedgerEntryResponse;
import com.tushargupta.paypulse.dto.WalletDtos.WalletResponse;
import com.tushargupta.paypulse.service.AuthService;
import com.tushargupta.paypulse.service.WalletService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/wallets")
@Tag(name = "Wallets", description = "Multi-currency wallet management and ledger statements")
public class WalletController {

    private final WalletService walletService;
    private final AuthService authService;

    public WalletController(WalletService walletService, AuthService authService) {
        this.walletService = walletService;
        this.authService = authService;
    }

    @PostMapping
    @Operation(summary = "Create a new currency wallet (INR, USD, EUR, GBP)")
    public ResponseEntity<WalletResponse> createWallet(
            Authentication auth,
            @Valid @RequestBody CreateWalletRequest request) {
        User owner = authService.getUserByEmail(auth.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(walletService.createWallet(owner, request));
    }

    @GetMapping
    @Operation(summary = "List all wallets belonging to the authenticated user")
    public ResponseEntity<List<WalletResponse>> listWallets(Authentication auth) {
        User owner = authService.getUserByEmail(auth.getName());
        return ResponseEntity.ok(walletService.listUserWallets(owner));
    }

    @GetMapping("/{walletNumber}/statement")
    @Operation(summary = "Fetch paginated double-entry ledger statement for a wallet")
    public ResponseEntity<Page<LedgerEntryResponse>> getStatement(
            Authentication auth,
            @PathVariable String walletNumber,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        User owner = authService.getUserByEmail(auth.getName());
        int safeSize = Math.min(Math.max(size, 1), 50);
        return ResponseEntity.ok(walletService.getWalletStatement(
                owner, walletNumber, PageRequest.of(Math.max(page, 0), safeSize)));
    }
}
