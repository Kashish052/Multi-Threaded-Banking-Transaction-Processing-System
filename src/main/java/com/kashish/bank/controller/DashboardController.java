
package com.kashish.bank.controller;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.kashish.bank.auth.model.AuthUser;
import com.kashish.bank.auth.repository.AuthRepository;
import com.kashish.bank.service.DashboardService;

@RestController
@RequestMapping("/api/dashboard")
@CrossOrigin(origins = "http://localhost:5173")
public class DashboardController {

    private final DashboardService dashboardService;
    private final AuthRepository authRepository;

    public DashboardController(
            DashboardService dashboardService,
            AuthRepository authRepository) {

        this.dashboardService = dashboardService;
        this.authRepository = authRepository;
    }

    // =====================================================
    // DASHBOARD STATISTICS
    // =====================================================

    @GetMapping("/stats")
    public Map<String, Object> getDashboardStats(
            Authentication authentication) {

        AuthUser user = getAuthenticatedUser(authentication);

        if ("ADMIN".equals(user.role())) {
            return dashboardService.getDashboardStats();
        }

        if ("CUSTOMER".equals(user.role())
                && user.customerId() != null) {

            return dashboardService.getCustomerDashboardStats(
                    user.customerId()
            );
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Dashboard access denied"
        );
    }

    // =====================================================
    // TRANSACTION VOLUME
    // =====================================================

    @GetMapping("/volume")
    public List<Map<String, Object>> getTransactionVolume(
            Authentication authentication) {

        AuthUser user = getAuthenticatedUser(authentication);

        if ("ADMIN".equals(user.role())) {
            return dashboardService.getTransactionVolume();
        }

        if ("CUSTOMER".equals(user.role())
                && user.customerId() != null) {

            return dashboardService.getCustomerTransactionVolume(
                    user.customerId()
            );
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Dashboard access denied"
        );
    }

    // =====================================================
    // TRANSACTION DISTRIBUTION
    // =====================================================

    @GetMapping("/distribution")
    public List<Map<String, Object>> getTransactionDistribution(
            Authentication authentication) {

        AuthUser user = getAuthenticatedUser(authentication);

        if ("ADMIN".equals(user.role())) {
            return dashboardService.getTransactionDistribution();
        }

        if ("CUSTOMER".equals(user.role())
                && user.customerId() != null) {

            return dashboardService
                    .getCustomerTransactionDistribution(
                            user.customerId()
                    );
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Dashboard access denied"
        );
    }

    // =====================================================
    // RECENT TRANSACTIONS
    // =====================================================

    @GetMapping("/recent-transactions")
    public List<Map<String, Object>> getRecentTransactions(
            Authentication authentication) {

        AuthUser user = getAuthenticatedUser(authentication);

        if ("ADMIN".equals(user.role())) {
            return dashboardService.getRecentTransactions();
        }

        if ("CUSTOMER".equals(user.role())
                && user.customerId() != null) {

            return dashboardService.getCustomerRecentTransactions(
                    user.customerId()
            );
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Dashboard access denied"
        );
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
                    "Authentication required"
            );
        }

        try {

            Long userId = Long.valueOf(authentication.getName());

            AuthUser user = authRepository.findById(userId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.UNAUTHORIZED,
                            "User not found"
                    ));

            if (!user.active()) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Account is inactive"
                );
            }

            return user;

        } catch (SQLException exception) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to identify authenticated user",
                    exception
            );

        } catch (NumberFormatException exception) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid user identity"
            );
        }
    }
}
