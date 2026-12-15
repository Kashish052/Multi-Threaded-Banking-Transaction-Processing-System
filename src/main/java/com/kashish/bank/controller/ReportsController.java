
package com.kashish.bank.controller;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.kashish.bank.auth.model.AuthUser;
import com.kashish.bank.auth.repository.AuthRepository;
import com.kashish.bank.service.ReportsService;

@RestController
@RequestMapping("/api/reports")
@CrossOrigin(origins = "http://localhost:5173")
public class ReportsController {

    private final ReportsService reportsService;
    private final AuthRepository authRepository;

    public ReportsController(
            ReportsService reportsService,
            AuthRepository authRepository) {
        this.reportsService = reportsService;
        this.authRepository = authRepository;
    }

    // =====================================================
    // SUMMARY
    // =====================================================

    @GetMapping("/summary")
    public Map<String, Object> getSummary(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to,

            @RequestParam(required = false) Long customerId,

            Authentication authentication) {

        AuthUser user = getAuthenticatedUser(authentication);
        validateDates(from, to);

        return reportsService.getSummary(
                from, to, resolveCustomerId(user, customerId));
    }

    // =====================================================
    // TRANSACTION TRENDS
    // =====================================================

    @GetMapping("/trends")
    public List<Map<String, Object>> getTrends(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to,

            @RequestParam(defaultValue = "DAY")
            String groupBy,

            @RequestParam(required = false) Long customerId,

            Authentication authentication) {

        AuthUser user = getAuthenticatedUser(authentication);
        validateDates(from, to);

        String normalized = groupBy.toUpperCase(Locale.ROOT);

        if (!List.of("DAY", "WEEK", "MONTH").contains(normalized)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "groupBy must be DAY, WEEK or MONTH");
        }

        return reportsService.getTrends(
                from, to, normalized,
                resolveCustomerId(user, customerId));
    }

    // =====================================================
    // DISTRIBUTION
    // =====================================================

    @GetMapping("/distribution")
    public List<Map<String, Object>> getDistribution(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to,

            @RequestParam(required = false) Long customerId,

            Authentication authentication) {

        AuthUser user = getAuthenticatedUser(authentication);
        validateDates(from, to);

        return reportsService.getDistribution(
                from, to, resolveCustomerId(user, customerId));
    }

    // =====================================================
    // REPORT 1: TOP 10 ACCOUNTS
    // =====================================================

    @GetMapping("/top-accounts")
    public List<Map<String, Object>> getTopAccounts(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to,

            @RequestParam(required = false) Long customerId,

            Authentication authentication) {

        AuthUser user = getAuthenticatedUser(authentication);
        validateDates(from, to);

        return reportsService.getTopAccounts(
                from, to, resolveCustomerId(user, customerId));
    }

    // =====================================================
    // REPORT 2: FAILED TRANSACTIONS BY REASON
    // =====================================================

    @GetMapping("/failed-by-reason")
    public List<Map<String, Object>> getFailedByReason(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to,

            @RequestParam(required = false) Long customerId,

            Authentication authentication) {

        AuthUser user = getAuthenticatedUser(authentication);
        validateDates(from, to);

        return reportsService.getFailedByReason(
                from, to, resolveCustomerId(user, customerId));
    }

    // =====================================================
    // REPORT 3: DAILY AMOUNT BY TYPE
    // =====================================================

    @GetMapping("/daily-amount-by-type")
    public List<Map<String, Object>> getDailyAmountByType(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to,

            @RequestParam(required = false) Long customerId,

            Authentication authentication) {

        AuthUser user = getAuthenticatedUser(authentication);
        validateDates(from, to);

        return reportsService.getDailyAmountByType(
                from, to, resolveCustomerId(user, customerId));
    }

    // =====================================================
    // REPORT 4: ACCOUNTS ABOVE TRANSACTION THRESHOLD
    // =====================================================

    @GetMapping("/accounts-above-threshold")
    public List<Map<String, Object>> getAccountsAboveThreshold(
            @RequestParam(defaultValue = "10") int threshold,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to,

            @RequestParam(required = false) Long customerId,

            Authentication authentication) {

        AuthUser user = getAuthenticatedUser(authentication);
        validateDates(from, to);

        if (threshold < 0 || threshold > 1_000_000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Threshold must be between 0 and 1000000");
        }

        return reportsService.getAccountsAboveThreshold(
                from, to, threshold,
                resolveCustomerId(user, customerId));
    }

    // =====================================================
    // PAGINATED TRANSACTION HISTORY
    // =====================================================

    @GetMapping("/transactions")
    public Map<String, Object> getTransactions(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to,

            @RequestParam(required = false) String type,

            @RequestParam(required = false) String status,

            @RequestParam(defaultValue = "0") int page,

            @RequestParam(defaultValue = "10") int size,

            @RequestParam(required = false) Long customerId,

            Authentication authentication) {

        AuthUser user = getAuthenticatedUser(authentication);
        validateDates(from, to);

        if (type != null && !type.isBlank()) {
            type = type.toUpperCase(Locale.ROOT);

            if (!List.of("DEPOSIT", "WITHDRAWAL", "TRANSFER")
                    .contains(type)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid transaction type");
            }
        }

        if (status != null && !status.isBlank()) {
            status = status.toUpperCase(Locale.ROOT);

            if (!List.of("SUCCESS", "FAILED", "REJECTED")
                    .contains(status)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid transaction status");
            }
        }

        if (page < 0 || size < 1 || size > 200) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid pagination values");
        }

        return reportsService.getTransactions(
                from, to, type, status,
                page, size,
                resolveCustomerId(user, customerId));
    }

    // =====================================================
    // DATE VALIDATION
    // =====================================================

    private void validateDates(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Start date cannot be after end date");
        }
    }

    // =====================================================
    // CUSTOMER ACCESS CONTROL
    // =====================================================

    private Long resolveCustomerId(
            AuthUser user,
            Long requestedCustomerId) {

        if ("ADMIN".equals(user.role())) {

            if (requestedCustomerId == null) {
                return null;
            }

            if (requestedCustomerId <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid customer ID");
            }

            return requestedCustomerId;
        }

        if ("CUSTOMER".equals(user.role())
                && user.customerId() != null
                && user.customerId() > 0) {

            Long ownCustomerId = user.customerId();

            if (requestedCustomerId != null
                    && !requestedCustomerId.equals(ownCustomerId)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You cannot access another customer's reports");
            }

            return ownCustomerId;
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Report access denied");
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
                        "Account is inactive");
            }

            return user;

        } catch (SQLException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to identify authenticated user",
                    exception);

        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid user identity");
        }
    }
}
