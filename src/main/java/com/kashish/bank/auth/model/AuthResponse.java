
package com.kashish.bank.auth.model;

public record AuthResponse(
        String token,
        String tokenType,
        Long userId,
        String fullName,
        String email,
        String role,
        Long customerId
) {}
