package com.kashish.bank.model;

import java.math.BigDecimal;

public record TransactionResult(String transactionId, TransactionStatus status, String reason,
                                BigDecimal sourceBalance, BigDecimal destinationBalance, long durationMillis) { }
