
package com.kashish.bank.auth.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CustomerLoginRequest(

        @NotNull(message = "Customer ID is required.")
        Long customerId,

        @NotBlank(message = "Password is required.")
        @Size(min = 8, max = 72,
                message = "Password must be between 8 and 72 characters.")
        String password

) {
}
