
package com.kashish.bank.controller;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.kashish.bank.auth.model.AuthUser;
import com.kashish.bank.auth.repository.AuthRepository;
import com.kashish.bank.service.AccountService;

@RestController
@RequestMapping("/api/accounts")
@CrossOrigin(origins = "http://localhost:5173")
public class AccountController {

    private static final Logger logger =
            LoggerFactory.getLogger(AccountController.class);

    private final AccountService accountService;
    private final AuthRepository authRepository;

    public AccountController(
            AccountService accountService,
            AuthRepository authRepository) {

        this.accountService = accountService;
        this.authRepository = authRepository;
    }

    // Get accounts for admin or customer
    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> getAccounts(
            Authentication authentication) {

        AuthUser user = getAuthenticatedUser(authentication);

        try {

            if ("ADMIN".equals(user.role())) {
                return ResponseEntity.ok(
                        accountService.getAllAccounts());
            }

            if ("CUSTOMER".equals(user.role())
                    && user.customerId() != null) {

                return ResponseEntity.ok(
                        accountService.getAccountsByCustomerId(
                                user.customerId()));
            }

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "No account access available");

        } catch (SQLException exception) {

            logger.error("Database error while retrieving accounts.",
                    exception);

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to retrieve account information");
        }
    }

    // Block account - Admin only
    @PatchMapping("/{accountNo}/block")
    public ResponseEntity<Map<String, String>> blockAccount(
            @PathVariable String accountNo,
            Authentication authentication) {

        AuthUser user = getAuthenticatedUser(authentication);

        if (!"ADMIN".equals(user.role())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only administrators can block accounts");
        }

        if (accountNo == null
                || accountNo.isBlank()
                || accountNo.length() > 30) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid account number");
        }

        try {

            accountService.blockAccount(accountNo);

            logger.info("Account {} successfully blocked by admin.",
                    accountNo);

            return ResponseEntity.ok(
                    Map.of(
                            "message", "Account blocked successfully",
                            "accountNo", accountNo,
                            "status", "FROZEN"
                    ));

        } catch (IllegalArgumentException exception) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    exception.getMessage());

        } catch (IllegalStateException exception) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    exception.getMessage());

        } catch (SQLException exception) {

            logger.error(
                    "Database error while blocking account: {}",
                    accountNo,
                    exception);

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to block account");
        }
    }

    // Verify authenticated user
    private AuthUser getAuthenticatedUser(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required");
        }

        try {

            Long userId = Long.valueOf(authentication.getName());

            AuthUser user = authRepository
                    .findById(userId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.UNAUTHORIZED,
                            "User not found"));

            if (!user.active()) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Account is inactive");
            }

            return user;

        } catch (NumberFormatException exception) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid user identity");

        } catch (SQLException exception) {

            logger.error("Unable to verify authenticated user.",
                    exception);

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to verify user authentication");
        }
    }
}
