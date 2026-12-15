
package com.kashish.bank.auth.service;

import java.security.SecureRandom;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.kashish.bank.auth.model.AuthResponse;
import com.kashish.bank.auth.model.AuthUser;
import com.kashish.bank.auth.model.LoginRequest;
import com.kashish.bank.auth.repository.AuthRepository;
import com.kashish.bank.auth.security.JwtService;

@Service
public class AuthService {

    private static final Logger log =
            LoggerFactory.getLogger(AuthService.class);


    private static final SecureRandom RANDOM = new SecureRandom();

    private final AuthRepository authRepository;
    private final PasswordService passwordService;
    private final JwtService jwtService;
    private final OtpService otpService;
    private final EmailService emailService;

    public AuthService(
            AuthRepository authRepository,
            PasswordService passwordService,
            JwtService jwtService,
            OtpService otpService,
            EmailService emailService) {

        this.authRepository = authRepository;
        this.passwordService = passwordService;
        this.jwtService = jwtService;
        this.otpService = otpService;
        this.emailService = emailService;
    }

    // =====================================================
    // LOGIN
    // =====================================================

    public AuthResponse login(LoginRequest request) {

        String email = normalizeEmail(request.email());

        log.info("Login attempt received for email: {}", email);

        try {
            AuthUser user = authRepository.findByEmail(email)
                    .orElseThrow(() ->
                            new IllegalArgumentException(
                                    "Invalid email or password."
                            ));

            if (!user.active()) {
                throw new IllegalStateException(
                        "Your account is not verified. Please verify your email first."
                );
            }

            boolean passwordMatches =
                    passwordService.verifyPassword(
                            request.password(),
                            user.passwordHash()
                    );

            if (!passwordMatches) {
                throw new IllegalArgumentException(
                        "Invalid email or password."
                );
            }

            log.info("Login successful for user ID: {}", user.userId());

            return createAuthResponse(user);

        } catch (SQLException exception) {

            log.error("Authentication database error: {}",
                    exception.getMessage());

            throw new IllegalStateException(
                    "Unable to authenticate user.",
                    exception
            );
        }
    }

    // =====================================================
    // CREATE LOGIN FOR EXISTING CUSTOMER
    // =====================================================

    public AuthResponse createLoginForExistingCustomer(
            Long customerId,
            String password) {

        if (customerId == null || customerId <= 0) {
            throw new IllegalArgumentException(
                    "A valid customer ID is required."
            );
        }

        validatePassword(password);

        try {
            String passwordHash =
                    passwordService.hashPassword(password);

            AuthUser user =
                    authRepository.createLoginForExistingCustomer(
                            customerId,
                            passwordHash
                    );

            return createAuthResponse(user);

        } catch (SQLIntegrityConstraintViolationException exception) {

            throw new IllegalArgumentException(
                    "A login account already exists for this customer or email.",
                    exception
            );

        } catch (SQLException exception) {

            throw new IllegalStateException(
                    "Unable to create customer login account.",
                    exception
            );
        }
    }

    // =====================================================
    // ADMIN: CREATE CUSTOMER + ACCOUNT + SEND EMAILS
    // =====================================================

    public AdminCustomerResult createCustomerWithAccount(
            String fullName,
            String email,
            String accountType) {

        fullName = validateName(fullName);
        email = normalizeEmail(email);

        if (accountType == null
                || !(accountType.equalsIgnoreCase("SAVINGS")
                || accountType.equalsIgnoreCase("CURRENT"))) {

            throw new IllegalArgumentException(
                    "Account type must be SAVINGS or CURRENT."
            );
        }

        accountType = accountType.toUpperCase(Locale.ROOT);

        try {

            if (authRepository.findByEmail(email).isPresent()) {
                throw new IllegalArgumentException(
                        "A user with this email already exists."
                );
            }

            // Generate a secure random temporary password.
            String initialPassword = generateTemporaryPassword();

            // Store only the hashed password in the database.
            String passwordHash =
                    passwordService.hashPassword(initialPassword);

            String accountNo = generateAccountNumber();

            AuthUser user = authRepository.createCustomerWithAccount(
                    fullName,
                    email,
                    passwordHash,
                    accountNo,
                    accountType
            );

            // EMAIL 1: Send temporary password first.
            emailService.sendCustomerTemporaryPassword(
                    user.email(),
                    user.fullName(),
                    initialPassword
            );

            log.info(
                    "Temporary password email sent to customer ID: {}",
                    user.userId()
            );

            // EMAIL 2: Send OTP after temporary password email.
            otpService.generateAndSendOtp(user.email());

            log.info(
                    "OTP email sent to customer ID: {}",
                    user.userId()
            );

            return new AdminCustomerResult(
                    user.userId(),
                    user.customerId(),
                    user.fullName(),
                    user.email(),
                    accountNo,
                    accountType,
                    "PENDING_EMAIL_VERIFICATION",
                    true
            );

        } catch (SQLIntegrityConstraintViolationException exception) {

            log.error(
                    "Customer creation constraint error: {}",
                    exception.getMessage()
            );

            throw new IllegalArgumentException(
                    "A customer with this email or account number already exists. Please retry.",
                    exception
            );

        } catch (SQLException exception) {

            log.error(
                    "Customer creation database error: {}",
                    exception.getMessage()
            );

            throw new IllegalStateException(
                    "Unable to create customer and bank account.",
                    exception
            );
        }
    }

    // =====================================================
    // GENERATE SECURE TEMPORARY PASSWORD
    // =====================================================

    private String generateTemporaryPassword() {

        String characters =
                "ABCDEFGHJKLMNPQRSTUVWXYZ"
                + "abcdefghijkmnopqrstuvwxyz"
                + "23456789"
                + "@#$%";

        StringBuilder password = new StringBuilder();

        for (int i = 0; i < 16; i++) {

            password.append(
                    characters.charAt(
                            RANDOM.nextInt(characters.length())
                    )
            );
        }

        return password.toString();
    }

    // =====================================================
    // GENERATE ACCOUNT NUMBER
    // =====================================================

    private String generateAccountNumber() {

        StringBuilder accountNumber = new StringBuilder("BF");

        for (int i = 0; i < 12; i++) {
            accountNumber.append(RANDOM.nextInt(10));
        }

        return accountNumber.toString();
    }

    // =====================================================
    // VALIDATE CUSTOMER NAME
    // =====================================================

    private String validateName(String fullName) {

        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException(
                    "Customer name is required."
            );
        }

        fullName = fullName.trim();

        if (fullName.length() > 120) {
            throw new IllegalArgumentException(
                    "Customer name cannot exceed 120 characters."
            );
        }

        return fullName;
    }

    // =====================================================
    // VALIDATE PASSWORD
    // =====================================================

    private void validatePassword(String password) {

        if (password == null
                || password.length() < 8
                || password.length() > 72) {

            throw new IllegalArgumentException(
                    "Password must be between 8 and 72 characters."
            );
        }
    }

    // =====================================================
    // AUTH RESPONSE
    // =====================================================

    private AuthResponse createAuthResponse(AuthUser user) {

        String token = jwtService.generateToken(user);

        return new AuthResponse(
                token,
                "Bearer",
                user.userId(),
                user.fullName(),
                user.email(),
                user.role(),
                user.customerId()
        );
    }

    // =====================================================
    // EMAIL NORMALIZATION
    // =====================================================

    private String normalizeEmail(String email) {

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException(
                    "Email is required."
            );
        }

        email = email.trim().toLowerCase(Locale.ROOT);

        if (email.length() > 150
                || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {

            throw new IllegalArgumentException(
                    "Please provide a valid email address."
            );
        }

        return email;
    }

    // =====================================================
    // ADMIN CUSTOMER CREATION RESULT
    // =====================================================

    public record AdminCustomerResult(
            Long userId,
            Long customerId,
            String fullName,
            String email,
            String accountNo,
            String accountType,
            String status,
            boolean otpSent
    ) {}
}
