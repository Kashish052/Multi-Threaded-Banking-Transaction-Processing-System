
package com.kashish.bank.auth.service;

import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.kashish.bank.auth.model.AuthUser;
import com.kashish.bank.auth.repository.AuthRepository;
import com.kashish.bank.auth.repository.OtpRepository;
import com.kashish.bank.auth.service.OtpRateLimitException;

@Service
public class OtpService {

    private static final int MAX_OTP_REQUESTS_PER_DAY = 5;
    private static final int OTP_COOLDOWN_SECONDS = 60;

    private final AuthRepository authRepository;
    private final OtpRepository otpRepository;
    private final PasswordService passwordService;
    private final EmailService emailService;

    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${bankflow.otp.expiry-minutes:5}")
    private int expiryMinutes;

    @Value("${bankflow.otp.max-attempts:5}")
    private int maxAttempts;

    public OtpService(
            AuthRepository authRepository,
            OtpRepository otpRepository,
            PasswordService passwordService,
            EmailService emailService
    ) {
        this.authRepository = authRepository;
        this.otpRepository = otpRepository;
        this.passwordService = passwordService;
        this.emailService = emailService;
    }

    // =====================================================
    // GENERATE AND SEND OTP
    // =====================================================

    public void generateAndSendOtp(String email) {

        String normalizedEmail = normalizeEmail(email);

        try {
            Optional<AuthUser> optionalUser =
                    authRepository.findByEmail(normalizedEmail);

            if (optionalUser.isEmpty()) {
                throw new IllegalArgumentException(
                        "No customer account found for this email."
                );
            }

            AuthUser user = optionalUser.get();

            if (user.active()) {
                throw new IllegalStateException(
                        "This account is already verified."
                );
            }

            // Check OTP request limits before generating a new OTP.
            OtpRepository.OtpRequestStatus requestStatus =
                    otpRepository.getOtpRequestStatus(user.userId());

            // Maximum 5 requests within 24 hours.
            if (requestStatus.requestCount()
                    >= MAX_OTP_REQUESTS_PER_DAY) {

                throw new IllegalStateException(
                        "OTP request limit reached. Please try again after 24 hours."
                );
            }

            // Minimum 60 seconds between requests.
            if (requestStatus.latestRequest() != null
                    && requestStatus.latestRequest().isAfter(
                            LocalDateTime.now().minusSeconds(
                                    OTP_COOLDOWN_SECONDS
                            )
                    )) {

                throw new OtpRateLimitException(
                        "OTP request limit reached. Please try again after 24 hours."
                );
            }

            // Generate a cryptographically secure 6-digit OTP.
            String otp = String.format(
                    "%06d",
                    secureRandom.nextInt(1_000_000)
            );

            // Store only the BCrypt hash.
            String otpHash = passwordService.hashPassword(otp);

            LocalDateTime expiryTime =
                    LocalDateTime.now().plusMinutes(expiryMinutes);

            // Invalidate any previous OTP.
            otpRepository.invalidatePreviousOtps(user.userId());

            // Save the new OTP hash.
            otpRepository.saveOtp(
                    user.userId(),
                    otpHash,
                    expiryTime
            );

            // Send the actual OTP to the customer's email.
            emailService.sendCustomerOtp(
                    user.email(),
                    user.fullName(),
                    otp
            );

        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Unable to process OTP request.",
                    exception
            );
        }
    }

    // =====================================================
    // VERIFY OTP AND SET CUSTOMER PASSWORD
    // =====================================================

    public void verifyOtpAndSetPassword(
            String email,
            String otp,
            String newPassword
    ) {

        String normalizedEmail = normalizeEmail(email);

        validateOtp(otp);
        validatePassword(newPassword);

        try {
            Optional<AuthUser> optionalUser =
                    authRepository.findByEmail(normalizedEmail);

            if (optionalUser.isEmpty()) {
                throw new IllegalArgumentException(
                        "No customer account found for this email."
                );
            }

            AuthUser user = optionalUser.get();

            if (user.active()) {
                throw new IllegalStateException(
                        "This account is already verified."
                );
            }

            // Hash the customer's chosen password.
            String passwordHash =
                    passwordService.hashPassword(newPassword);

            // Verify OTP and activate the customer account.
            OtpRepository.VerificationResult result =
                    otpRepository.verifyOtpAndActivate(
                            user.userId(),
                            otp,
                            passwordHash,
                            maxAttempts,
                            passwordService
                    );

            switch (result) {

                case SUCCESS -> {
                    // Account activated successfully.
                }

                case INVALID_OTP ->
                        throw new IllegalArgumentException(
                                "Invalid OTP. Please check and try again."
                        );

                case INVALID_OR_EXPIRED ->
                        throw new IllegalArgumentException(
                                "OTP has expired or is no longer valid. Request a new OTP."
                        );

                case MAX_ATTEMPTS_REACHED ->
                        throw new IllegalArgumentException(
                                "Maximum OTP verification attempts reached. Request a new OTP."
                        );

                case ACCOUNT_ALREADY_ACTIVE ->
                        throw new IllegalStateException(
                                "This account is already verified."
                        );
            }

        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Unable to verify OTP. Please try again.",
                    exception
            );
        }
    }

    // =====================================================
    // EMAIL NORMALIZATION
    // =====================================================

    private String normalizeEmail(String email) {

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException(
                    "Email address is required."
            );
        }

        return email.trim().toLowerCase(Locale.ROOT);
    }

    // =====================================================
    // OTP VALIDATION
    // =====================================================

    private void validateOtp(String otp) {

        if (otp == null || !otp.matches("\\d{6}")) {
            throw new IllegalArgumentException(
                    "OTP must contain exactly 6 digits."
            );
        }
    }

    // =====================================================
    // PASSWORD VALIDATION
    // =====================================================

    private void validatePassword(String password) {

        if (password == null
                || password.length() < 8
                || password.length() > 72) {

            throw new IllegalArgumentException(
                    "Password must contain between 8 and 72 characters."
            );
        }
    }
}
