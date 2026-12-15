package com.kashish.bank.exception;

public final class AccountNotFoundException extends BankingException {
    public AccountNotFoundException(String account) { super("Account not found: " + account); }
}
