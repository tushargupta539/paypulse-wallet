package com.tushargupta.paypulse.controller;

import com.tushargupta.paypulse.domain.entity.User;
import com.tushargupta.paypulse.dto.WalletDtos.AnalyticsSummaryResponse;
import com.tushargupta.paypulse.dto.WalletDtos.MerchantPaymentRequest;
import com.tushargupta.paypulse.dto.WalletDtos.TopUpRequest;
import com.tushargupta.paypulse.dto.WalletDtos.TransactionResponse;
import com.tushargupta.paypulse.dto.WalletDtos.TransferRequest;
import com.tushargupta.paypulse.service.AuthService;
import com.tushargupta.paypulse.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transactions")
@Tag(name = "Transactions", description = "ACID top-ups, P2P FX transfers, merchant payments, and SQL analytics")
public class TransactionController {

    private final TransactionService transactionService;
    private final AuthService authService;

    public TransactionController(TransactionService transactionService, AuthService authService) {
        this.transactionService = transactionService;
        this.authService = authService;
    }

    @PostMapping("/topup")
    @Operation(summary = "Add funds to an owned wallet (idempotent)")
    public ResponseEntity<TransactionResponse> topUp(
            Authentication auth,
            @Valid @RequestBody TopUpRequest request) {
        User actor = authService.getUserByEmail(auth.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(transactionService.topUp(actor, request));
    }

    @PostMapping("/transfer")
    @Operation(summary = "Transfer funds between wallets with deadlock-safe locking and live FX conversion")
    public ResponseEntity<TransactionResponse> transfer(
            Authentication auth,
            @Valid @RequestBody TransferRequest request) {
        User actor = authService.getUserByEmail(auth.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(transactionService.transfer(actor, request));
    }

    @PostMapping("/merchant-pay")
    @Operation(summary = "Pay a registered merchant and trigger an async third-party webhook callback")
    public ResponseEntity<TransactionResponse> payMerchant(
            Authentication auth,
            @Valid @RequestBody MerchantPaymentRequest request) {
        User actor = authService.getUserByEmail(auth.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(transactionService.payMerchant(actor, request));
    }

    @GetMapping
    @Operation(summary = "List paginated transaction history for the authenticated user")
    public ResponseEntity<Page<TransactionResponse>> history(
            Authentication auth,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        User actor = authService.getUserByEmail(auth.getName());
        int safeSize = Math.min(Math.max(size, 1), 50);
        return ResponseEntity.ok(transactionService.listUserTransactions(
                actor, PageRequest.of(Math.max(page, 0), safeSize)));
    }

    @GetMapping("/analytics")
    @Operation(summary = "SQL aggregate summary of transaction volume grouped by type")
    public ResponseEntity<AnalyticsSummaryResponse> analytics(Authentication auth) {
        User actor = authService.getUserByEmail(auth.getName());
        return ResponseEntity.ok(transactionService.getUserAnalytics(actor));
    }
}
