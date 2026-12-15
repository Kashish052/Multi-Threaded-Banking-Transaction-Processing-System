package com.kashish.bank.exception;

public final class DuplicateTransactionException extends BankingException {
    public DuplicateTransactionException(String id) { super("Transaction ID has already been processed: " + id); }
}
