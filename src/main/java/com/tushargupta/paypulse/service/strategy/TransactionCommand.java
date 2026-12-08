package com.tushargupta.paypulse.service.strategy;

import com.tushargupta.paypulse.domain.entity.User;
import com.tushargupta.paypulse.domain.enums.TransactionType;

import java.math.BigDecimal;

/**
 * Unified command object passed to OOP TransactionProcessor strategies.
 */
public record TransactionCommand(
        TransactionType type,
        User actor,
        String sourceWalletNumber,
        String targetWalletNumber,
        String merchantCode,
        BigDecimal amount,
        String idempotencyKey,
        String description
) {}
