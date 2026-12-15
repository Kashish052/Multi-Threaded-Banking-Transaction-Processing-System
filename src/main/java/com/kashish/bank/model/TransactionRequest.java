package com.kashish.bank.model;

import java.math.BigDecimal;
import java.util.Objects;

public record TransactionRequest(String transactionId, String sourceAccount, String destinationAccount,
                                 BigDecimal amount, TransactionType type) {
    public TransactionRequest {
        transactionId = Objects.requireNonNull(transactionId, "transactionId").trim();
        sourceAccount = sourceAccount == null ? null : sourceAccount.trim();
        destinationAccount = destinationAccount == null ? null : destinationAccount.trim();
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(type, "type");
        if (transactionId.isBlank()) throw new IllegalArgumentException("Transaction ID is required");
        if (amount.scale() > 2 || amount.signum() <= 0) throw new IllegalArgumentException("Amount must be positive with at most two decimal places");
    }
}
