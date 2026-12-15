
package com.kashish.bank.controller;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.kashish.bank.auth.model.AuthUser;
import com.kashish.bank.auth.repository.AuthRepository;
import com.kashish.bank.exception.BankingException;
import com.kashish.bank.exception.DuplicateTransactionException;
import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionResult;
import com.kashish.bank.model.TransactionType;
import com.kashish.bank.service.AccountService;
import com.kashish.bank.service.TransactionProcessor;
import com.kashish.bank.service.TransactionService;

@RestController
@RequestMapping("/api/transactions")
@CrossOrigin(origins = "http://localhost:5173")
public class TransactionController {

    private final TransactionProcessor transactionProcessor;
    private final TransactionService transactionService;
    private final AuthRepository authRepository;
    private final AccountService accountService;

    public TransactionController(
            TransactionProcessor transactionProcessor,
            TransactionService transactionService,
            AuthRepository authRepository,
            AccountService accountService) {

        this.transactionProcessor = transactionProcessor;
        this.transactionService = transactionService;
        this.authRepository = authRepository;
        this.accountService = accountService;
    }

    // =====================================================
    // GET PAGINATED TRANSACTION HISTORY
    // =====================================================

    @GetMapping
    public ResponseEntity<Map<String, Object>> getTransactions(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        AuthUser user = getAuthenticatedUser(authentication);

        if ("ADMIN".equals(user.role())) {

            return ResponseEntity.ok(
                    transactionService.getAllTransactions(
                            page, size));
        }

        if ("CUSTOMER".equals(user.role())
                && user.customerId() != null) {

            return ResponseEntity.ok(
                    transactionService.getTransactionsByCustomerId(
                            user.customerId(), page, size));
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "You are not authorized to view transactions");
    }

    // =====================================================
    // PROCESS TRANSACTION
    // =====================================================

    @PostMapping
    public ResponseEntity<?> processTransaction(
            @RequestBody TransactionRequest request,
            Authentication authentication) {

        try {

            AuthUser user = getAuthenticatedUser(authentication);

            if ("CUSTOMER".equals(user.role())) {

                validateCustomerOwnership(user, request);

            } else if (!"ADMIN".equals(user.role())) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You are not authorized to process transactions");
            }

            TransactionResult result =
                    transactionProcessor.process(request);

            return ResponseEntity.ok(result);

        } catch (DuplicateTransactionException exception) {

            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of(
                            "status", "REJECTED",
                            "message", exception.getMessage()
                    ));

        } catch (BankingException exception) {

            return ResponseEntity.unprocessableEntity()
                    .body(Map.of(
                            "status", "FAILED",
                            "message", exception.getMessage()
                    ));
        }
    }

    // =====================================================
    // AUTHENTICATED USER
    // =====================================================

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

            AuthUser user = authRepository.findById(userId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.UNAUTHORIZED,
                            "User not found"));

            if (!user.active()) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Your account is inactive");
            }

            return user;

        } catch (SQLException exception) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to verify user");

        } catch (NumberFormatException exception) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid user identity");
        }
    }

    // =====================================================
    // CUSTOMER ACCOUNT OWNERSHIP VALIDATION
    // =====================================================

    private void validateCustomerOwnership(
            AuthUser user,
            TransactionRequest request) {

        if (user.customerId() == null) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Customer profile not found");
        }

        if (request == null || request.type() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid transaction request");
        }

        try {

            List<Map<String, Object>> accounts =
                    accountService.getAccountsByCustomerId(
                            user.customerId());

            // Source account must always belong to the customer
            // whenever the transaction requires a source account.

            boolean sourceOwned =
                    request.sourceAccount() == null
                    || ownsAccount(accounts, request.sourceAccount());

            // For TRANSFER, the destination can belong to
            // another customer.
            //
            // For DEPOSIT, destination must belong to this customer.

            boolean destinationOwned;

            if (request.type() == TransactionType.TRANSFER) {

                destinationOwned = true;

            } else {

                destinationOwned =
                        request.destinationAccount() == null
                        || ownsAccount(
                                accounts,
                                request.destinationAccount());
            }

            if (!sourceOwned) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can only transact from your own accounts");
            }

            if (!destinationOwned) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can only deposit into your own accounts");
            }

        } catch (ResponseStatusException exception) {

            throw exception;

        } catch (SQLException exception) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to verify customer account ownership");
        }
    }

    // =====================================================
    // CHECK ACCOUNT OWNERSHIP
    // =====================================================

    private boolean ownsAccount(
            List<Map<String, Object>> accounts,
            String accountNumber) {

        if (accountNumber == null || accountNumber.isBlank()) {
            return false;
        }

        return accounts.stream().anyMatch(account ->
                accountNumber.equals(
                        String.valueOf(account.get("accountId"))));
    }
}
