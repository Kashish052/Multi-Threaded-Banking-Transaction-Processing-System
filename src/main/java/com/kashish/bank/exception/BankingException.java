package com.kashish.bank.exception;

public class BankingException extends Exception {
    public BankingException(String message) { super(message); }
    public BankingException(String message, Throwable cause) { super(message, cause); }
}
