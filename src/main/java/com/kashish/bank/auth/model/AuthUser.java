
package com.kashish.bank.auth.model;

public record AuthUser(
        Long userId,
        String fullName,
        String email,
        String passwordHash,
        String role,
        Long customerId,
        boolean active
) {}
