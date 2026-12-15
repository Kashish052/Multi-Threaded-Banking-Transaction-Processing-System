
package com.kashish.bank.auth.model;

public record AdminCustomerCreationResponse(
        Long userId,
        Long customerId,
        String fullName,
        String email,
        String accountNo,
        String accountType,
        String temporaryPassword,
        String role
) {
}
