
package com.kashish.bank.controller;

import java.sql.SQLException;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.kashish.bank.auth.model.AuthUser;
import com.kashish.bank.auth.repository.AuthRepository;
import com.kashish.bank.service.TransactionService;

@RestController
@RequestMapping("/api/transaction-history")
@CrossOrigin(origins = "http://localhost:5173")
public class TransactionHistoryController {

    private final TransactionService transactionService;
    private final AuthRepository authRepository;

    public TransactionHistoryController(
            TransactionService transactionService,
            AuthRepository authRepository) {

        this.transactionService = transactionService;
        this.authRepository = authRepository;
    }

    // =====================================================
    // GET PAGINATED TRANSACTION HISTORY
    // =====================================================

    @GetMapping
    public ResponseEntity<Map<String, Object>> getTransactions(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required");
        }

        try {

            Long userId = Long.valueOf(authentication.getName());

            AuthUser user = authRepository.findById(userId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.UNAUTHORIZED,
                            "User not found"));

            if (!user.active()) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Account is inactive");
            }

            if ("ADMIN".equals(user.role())) {

                return ResponseEntity.ok(
                        transactionService.getAllTransactions(
                                page, size));
            }

            if ("CUSTOMER".equals(user.role())
                    && user.customerId() != null) {

                return ResponseEntity.ok(
                        transactionService.getTransactionsByCustomerId(
                                user.customerId(),
                                page,
                                size));
            }

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "No transaction access available");

        } catch (SQLException exception) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to retrieve transaction history",
                    exception);

        } catch (NumberFormatException exception) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid user identity");
        }
    }
}
