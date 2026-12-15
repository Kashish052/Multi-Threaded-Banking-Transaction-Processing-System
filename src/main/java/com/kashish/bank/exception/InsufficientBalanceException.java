package com.kashish.bank.exception;

public final class InsufficientBalanceException extends BankingException {
    public InsufficientBalanceException(String account) { super("Insufficient available balance for account: " + account); }
}
