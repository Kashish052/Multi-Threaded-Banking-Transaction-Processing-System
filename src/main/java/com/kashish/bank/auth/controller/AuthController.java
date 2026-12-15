
package com.kashish.bank.auth.controller;

import java.sql.SQLException;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.kashish.bank.auth.model.AuthResponse;
import com.kashish.bank.auth.model.AuthUser;
import com.kashish.bank.auth.model.CustomerLoginRequest;
import com.kashish.bank.auth.model.LoginRequest;
import com.kashish.bank.auth.repository.AuthRepository;
import com.kashish.bank.auth.service.AuthService;
import com.kashish.bank.auth.service.OtpRateLimitException;
import com.kashish.bank.auth.service.OtpService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthRepository authRepository;
    private final OtpService otpService;

    public AuthController(
            AuthService authService,
            AuthRepository authRepository,
            OtpService otpService) {

        this.authService = authService;
        this.authRepository = authRepository;
        this.otpService = otpService;
    }

    // =====================================================
    // LOGIN
    // =====================================================

    @PostMapping("/login")
    public AuthResponse login(
            @Valid @RequestBody LoginRequest request) {

        return authService.login(request);
    }

    // =====================================================
    // VERIFY CUSTOMER EMAIL OTP + SET PASSWORD
    // =====================================================

    @PostMapping("/verify-otp")
    public ResponseEntity<Map<String, String>> verifyOtp(
            @Valid @RequestBody VerifyOtpRequest request) {

        try {

            otpService.verifyOtpAndSetPassword(
                    request.email(),
                    request.otp(),
                    request.newPassword()
            );

            return ResponseEntity.ok(
                    Map.of(
                            "status", "SUCCESS",
                            "message", "Email verified successfully. Your password has been set. You can now log in."
                    )
            );

        } catch (IllegalArgumentException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage()
            );

        } catch (IllegalStateException exception) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    exception.getMessage()
            );
        }
    }

    // =====================================================
    // RESEND CUSTOMER EMAIL OTP
    // =====================================================

    @PostMapping("/resend-otp")
    public ResponseEntity<Map<String, String>> resendOtp(
            @Valid @RequestBody ResendOtpRequest request) {

        try {

            otpService.generateAndSendOtp(request.email());

            return ResponseEntity.ok(
                    Map.of(
                            "status", "SUCCESS",
                            "message", "A new verification OTP has been sent to your email address."
                    )
            );

        } catch (OtpRateLimitException exception) {

            return ResponseEntity
                    .status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(
                            Map.of(
                                    "status", "RATE_LIMITED",
                                    "message", exception.getMessage()
                            )
                    );

        } catch (IllegalArgumentException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage()
            );

        } catch (IllegalStateException exception) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to send verification OTP. Please try again later."
            );
        }
    }

    // =====================================================
    // ADMIN: CREATE CUSTOMER + ACCOUNT + LOGIN
    // =====================================================

    @PostMapping("/admin/create-customer")
    public ResponseEntity<?> createCustomer(
            @Valid @RequestBody CreateCustomerRequest request,
            Authentication authentication) {

        requireAdmin(authentication);

        try {

            AuthService.AdminCustomerResult result =
                    authService.createCustomerWithAccount(
                            request.fullName(),
                            request.email(),
                            request.accountType()
                    );

            return ResponseEntity
                    .status(HttpStatus.CREATED)
                    .body(result);

        } catch (IllegalArgumentException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage()
            );
        }
    }

    // =====================================================
    // ADMIN: CREATE LOGIN FOR EXISTING CUSTOMER
    // =====================================================

    @PostMapping("/admin/create-customer-login")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse createCustomerLogin(
            @Valid @RequestBody CustomerLoginRequest request,
            Authentication authentication) {

        requireAdmin(authentication);

        if (request.customerId() == null
                || request.customerId() <= 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid customer ID is required."
            );
        }

        try {

            return authService.createLoginForExistingCustomer(
                    request.customerId(),
                    request.password()
            );

        } catch (IllegalArgumentException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage()
            );
        }
    }

    // =====================================================
    // CURRENT LOGGED-IN USER
    // =====================================================

    @GetMapping("/me")
    public Map<String, Object> currentUser(
            Authentication authentication) {

        AuthUser user = getAuthenticatedUser(authentication);

        return Map.of(
                "userId", user.userId(),
                "fullName", user.fullName(),
                "email", user.email(),
                "role", user.role(),
                "customerId", user.customerId() == null
                        ? ""
                        : user.customerId()
        );
    }

    // =====================================================
    // ADMIN AUTHORIZATION
    // =====================================================

    private AuthUser requireAdmin(
            Authentication authentication) {

        AuthUser user = getAuthenticatedUser(authentication);

        if (!"ADMIN".equalsIgnoreCase(user.role())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only administrators can perform this operation."
            );
        }

        return user;
    }

    // =====================================================
    // GET AUTHENTICATED USER
    // =====================================================

    private AuthUser getAuthenticatedUser(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required."
            );
        }

        try {

            Long userId = Long.valueOf(authentication.getName());

            return authRepository.findById(userId)
                    .filter(AuthUser::active)
                    .orElseThrow(() ->
                            new ResponseStatusException(
                                    HttpStatus.UNAUTHORIZED,
                                    "User account not found or inactive."
                            ));

        } catch (NumberFormatException exception) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid user identity."
            );

        } catch (SQLException exception) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to retrieve user profile."
            );
        }
    }

    // =====================================================
    // ADMIN CREATE CUSTOMER REQUEST
    // =====================================================

    public record CreateCustomerRequest(

            @NotBlank(message = "Customer name is required.")
            @Size(max = 120, message = "Name cannot exceed 120 characters.")
            String fullName,

            @NotBlank(message = "Email is required.")
            @Email(message = "Enter a valid email address.")
            @Size(max = 150, message = "Email cannot exceed 150 characters.")
            String email,

            @NotBlank(message = "Account type is required.")
            @Pattern(
                    regexp = "(?i)SAVINGS|CURRENT",
                    message = "Account type must be SAVINGS or CURRENT."
            )
            String accountType

    ) {}

    // =====================================================
    // VERIFY OTP REQUEST
    // =====================================================

    public record VerifyOtpRequest(

            @NotBlank(message = "Email is required.")
            @Email(message = "Enter a valid email address.")
            String email,

            @NotBlank(message = "OTP is required.")
            @Pattern(
                    regexp = "^\\d{6}$",
                    message = "OTP must contain exactly six digits."
            )
            String otp,

            @NotBlank(message = "New password is required.")
            @Size(
                    min = 8,
                    max = 72,
                    message = "Password must be between 8 and 72 characters."
            )
            String newPassword

    ) {}

    // =====================================================
    // RESEND OTP REQUEST
    // =====================================================

    public record ResendOtpRequest(

            @NotBlank(message = "Email is required.")
            @Email(message = "Enter a valid email address.")
            @Size(max = 150, message = "Email cannot exceed 150 characters.")
            String email

    ) {}
}
