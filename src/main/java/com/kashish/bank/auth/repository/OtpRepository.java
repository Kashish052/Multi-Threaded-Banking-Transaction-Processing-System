
package com.kashish.bank.auth.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.kashish.bank.auth.service.PasswordService;
import com.kashish.bank.config.Database;

@Repository
public class OtpRepository {

    // =====================================================
    // INVALIDATE PREVIOUS OTPS
    // =====================================================

    public void invalidatePreviousOtps(Long userId)
            throws SQLException {

        String sql = """
                UPDATE customer_email_otp
                SET consumed_at = CURRENT_TIMESTAMP
                WHERE user_id = ?
                  AND consumed_at IS NULL
                """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, userId);
            statement.executeUpdate();
        }
    }

    // =====================================================
    // SAVE OTP HASH
    // =====================================================

    public void saveOtp(
            Long userId,
            String otpHash,
            LocalDateTime expiresAt) throws SQLException {

        String sql = """
                INSERT INTO customer_email_otp
                    (user_id, otp_hash, expires_at, attempts)
                VALUES (?, ?, ?, 0)
                """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, userId);
            statement.setString(2, otpHash);
            statement.setTimestamp(
                    3,
                    Timestamp.valueOf(expiresAt)
            );

            statement.executeUpdate();
        }
    }

    // =====================================================
    // FIND LATEST ACTIVE OTP
    // =====================================================

    public Optional<OtpRecord> findLatestActiveOtp(Long userId)
            throws SQLException {

        String sql = """
                SELECT otp_id, otp_hash, expires_at, attempts
                FROM customer_email_otp
                WHERE user_id = ?
                  AND consumed_at IS NULL
                  AND expires_at > CURRENT_TIMESTAMP
                ORDER BY created_at DESC, otp_id DESC
                LIMIT 1
                """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, userId);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {

                    OtpRecord record = new OtpRecord(
                            result.getLong("otp_id"),
                            result.getString("otp_hash"),
                            result.getTimestamp("expires_at")
                                    .toLocalDateTime(),
                            result.getInt("attempts")
                    );

                    return Optional.of(record);
                }
            }
        }

        return Optional.empty();
    }

    // =====================================================
    // INCREMENT OTP ATTEMPTS
    // =====================================================

    public void incrementAttempts(Long otpId)
            throws SQLException {

        String sql = """
                UPDATE customer_email_otp
                SET attempts = attempts + 1
                WHERE otp_id = ?
                  AND consumed_at IS NULL
                """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, otpId);
            statement.executeUpdate();
        }
    }

    // =====================================================
    // CONSUME OTP
    // =====================================================

    public void consumeOtp(Long otpId)
            throws SQLException {

        String sql = """
                UPDATE customer_email_otp
                SET consumed_at = CURRENT_TIMESTAMP,
                    verified_at = CURRENT_TIMESTAMP
                WHERE otp_id = ?
                  AND consumed_at IS NULL
                """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, otpId);
            statement.executeUpdate();
        }
    }

    // =====================================================
    // VERIFY OTP + ACTIVATE CUSTOMER
    // ALL OPERATIONS USE ONE TRANSACTION
    // =====================================================

    public VerificationResult verifyOtpAndActivate(
            Long userId,
            String rawOtp,
            String newPasswordHash,
            int maxAttempts,
            PasswordService passwordService) throws SQLException {

        String selectSql = """
                SELECT otp_id, otp_hash, expires_at, attempts
                FROM customer_email_otp
                WHERE user_id = ?
                  AND consumed_at IS NULL
                ORDER BY created_at DESC, otp_id DESC
                LIMIT 1
                FOR UPDATE
                """;

        String incrementSql = """
                UPDATE customer_email_otp
                SET attempts = attempts + 1,
                    consumed_at = CASE
                        WHEN attempts + 1 >= ? THEN CURRENT_TIMESTAMP
                        ELSE consumed_at
                    END
                WHERE otp_id = ?
                  AND consumed_at IS NULL
                """;

        String activateSql = """
                UPDATE auth_users
                SET password_hash = ?,
                    is_active = TRUE,
                    updated_at = CURRENT_TIMESTAMP
                WHERE user_id = ?
                  AND is_active = FALSE
                """;

        String consumeSql = """
                UPDATE customer_email_otp
                SET consumed_at = CURRENT_TIMESTAMP,
                    verified_at = CURRENT_TIMESTAMP
                WHERE otp_id = ?
                  AND consumed_at IS NULL
                """;

        try (Connection connection = Database.getConnection()) {

            connection.setAutoCommit(false);

            try {

                long otpId;
                String storedHash;
                LocalDateTime expiresAt;
                int attempts;

                // 1. Lock the latest unused OTP.
                try (PreparedStatement statement =
                             connection.prepareStatement(selectSql)) {

                    statement.setLong(1, userId);

                    try (ResultSet result = statement.executeQuery()) {

                        if (!result.next()) {
                            connection.rollback();
                            return VerificationResult.INVALID_OR_EXPIRED;
                        }

                        otpId = result.getLong("otp_id");
                        storedHash = result.getString("otp_hash");
                        expiresAt = result.getTimestamp("expires_at")
                                .toLocalDateTime();
                        attempts = result.getInt("attempts");
                    }
                }

                // 2. Check expiry.
                if (!expiresAt.isAfter(LocalDateTime.now())) {
                    try (PreparedStatement statement =
                                 connection.prepareStatement(consumeSql)) {

                        statement.setLong(1, otpId);
                        statement.executeUpdate();
                    }

                    connection.commit();
                    return VerificationResult.INVALID_OR_EXPIRED;
                }

                // 3. Check attempt limit.
                if (attempts >= maxAttempts) {
                    try (PreparedStatement statement =
                                 connection.prepareStatement(consumeSql)) {

                        statement.setLong(1, otpId);
                        statement.executeUpdate();
                    }

                    connection.commit();
                    return VerificationResult.MAX_ATTEMPTS_REACHED;
                }

                // 4. Verify the submitted OTP against its hash.
                boolean matches = passwordService.verifyPassword(
                        rawOtp,
                        storedHash
                );

                if (!matches) {

                    try (PreparedStatement statement =
                                 connection.prepareStatement(incrementSql)) {

                        statement.setInt(1, maxAttempts);
                        statement.setLong(2, otpId);
                        statement.executeUpdate();
                    }

                    connection.commit();

                    return attempts + 1 >= maxAttempts
                            ? VerificationResult.MAX_ATTEMPTS_REACHED
                            : VerificationResult.INVALID_OTP;
                }

                // 5. Activate customer and save the new password.
                try (PreparedStatement statement =
                             connection.prepareStatement(activateSql)) {

                    statement.setString(1, newPasswordHash);
                    statement.setLong(2, userId);

                    if (statement.executeUpdate() != 1) {
                        connection.rollback();
                        return VerificationResult.ACCOUNT_ALREADY_ACTIVE;
                    }
                }

                // 6. Consume OTP permanently.
                try (PreparedStatement statement =
                             connection.prepareStatement(consumeSql)) {

                    statement.setLong(1, otpId);

                    if (statement.executeUpdate() != 1) {
                        throw new SQLException(
                                "Unable to consume verified OTP."
                        );
                    }
                }

                connection.commit();

                return VerificationResult.SUCCESS;

            } catch (SQLException | RuntimeException exception) {

                connection.rollback();
                throw exception;

            } finally {

                connection.setAutoCommit(true);
            }
        }
    }

    // =====================================================
    // VERIFICATION RESULT
    // =====================================================

    public enum VerificationResult {
        SUCCESS,
        INVALID_OTP,
        INVALID_OR_EXPIRED,
        MAX_ATTEMPTS_REACHED,
        ACCOUNT_ALREADY_ACTIVE
    }

    // =====================================================
    // OTP RECORD
    // =====================================================

    public record OtpRecord(
            Long otpId,
            String otpHash,
            LocalDateTime expiresAt,
            int attempts
    ) {}

    // =====================================================
    // CHECK OTP REQUEST RATE LIMIT
    // =====================================================

    public OtpRequestStatus getOtpRequestStatus(Long userId)
            throws SQLException {

        String sql = """
                SELECT
                    COUNT(*) AS request_count,
                    MAX(created_at) AS latest_request
                FROM customer_email_otp
                WHERE user_id = ?
                  AND created_at >= DATE_SUB(
                      CURRENT_TIMESTAMP,
                      INTERVAL 24 HOUR
                  )
                """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, userId);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {

                    int requestCount =
                            result.getInt("request_count");

                    Timestamp latestTimestamp =
                            result.getTimestamp("latest_request");

                    LocalDateTime latestRequest =
                            latestTimestamp == null
                                    ? null
                                    : latestTimestamp.toLocalDateTime();

                    return new OtpRequestStatus(
                            requestCount,
                            latestRequest
                    );
                }
            }
        }

        return new OtpRequestStatus(0, null);
    }

    public record OtpRequestStatus(
            int requestCount,
            LocalDateTime latestRequest
    ) {}

}
