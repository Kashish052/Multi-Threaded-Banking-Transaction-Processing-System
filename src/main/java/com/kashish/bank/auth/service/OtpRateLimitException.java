
package com.kashish.bank.auth.service;

public class OtpRateLimitException extends IllegalStateException {

    public OtpRateLimitException(String message) {
        super(message);
    }
}
