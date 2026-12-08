package com.tushargupta.paypulse.service.strategy;

import com.tushargupta.paypulse.domain.entity.TransactionRecord;
import com.tushargupta.paypulse.domain.enums.TransactionType;

/**
 * Strategy interface for executing distinct financial transaction workflows (Open/Closed Principle).
 */
public interface TransactionProcessor {

    TransactionType supportedType();

    TransactionRecord process(TransactionCommand command);
}
