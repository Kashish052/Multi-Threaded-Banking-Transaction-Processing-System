
package com.kashish.bank.auth.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import com.kashish.bank.auth.model.AuthUser;
import com.kashish.bank.config.Database;

@Repository
public class AuthRepository {

    // =====================================================
    // FIND USER BY EMAIL
    // =====================================================

    public Optional<AuthUser> findByEmail(String email)
            throws SQLException {

        String sql = """
                SELECT user_id, full_name, email, password_hash,
                       role, customer_id, is_active
                FROM auth_users
                WHERE email = ?
                LIMIT 1
                """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, email);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {
                    return Optional.of(mapUser(result));
                }

                return Optional.empty();
            }
        }
    }

    // =====================================================
    // FIND USER BY ID
    // =====================================================

    public Optional<AuthUser> findById(Long userId)
            throws SQLException {

        String sql = """
                SELECT user_id, full_name, email, password_hash,
                       role, customer_id, is_active
                FROM auth_users
                WHERE user_id = ?
                LIMIT 1
                """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, userId);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {
                    return Optional.of(mapUser(result));
                }

                return Optional.empty();
            }
        }
    }

    // =====================================================
    // CREATE CUSTOMER WITH LOGIN
    // =====================================================

    public AuthUser createCustomer(
            String fullName,
            String email,
            String passwordHash) throws SQLException {

        String customerSql = """
                INSERT INTO customer (full_name, email)
                VALUES (?, ?)
                """;

        String authSql = """
                INSERT INTO auth_users
                    (full_name, email, password_hash,
                     role, customer_id, is_active)
                VALUES (?, ?, ?, 'CUSTOMER', ?, TRUE)
                """;

        try (Connection connection = Database.getConnection()) {

            connection.setAutoCommit(false);

            try {
                long customerId = insertCustomer(
                        connection,
                        customerSql,
                        fullName,
                        email
                );
                LoggerFactory.getLogger(AuthRepository.class).info("Customer created with ID: {}", customerId);

                long userId = insertAuthUser(
                        connection,
                        authSql,
                        fullName,
                        email,
                        passwordHash,
                        customerId
                );

                LoggerFactory.getLogger(AuthRepository.class).info("Auth user created with ID: {}", userId);
                AuthUser user = findUserById(
                        connection,
                        userId
                );

                connection.commit();

                return user;

            } catch (SQLException | RuntimeException exception) {

                connection.rollback();
                throw exception;

            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    // =====================================================
    // CREATE LOGIN FOR EXISTING CUSTOMER
    // =====================================================

    public AuthUser createLoginForExistingCustomer(
            Long customerId,
            String passwordHash) throws SQLException {

        String lockCustomerSql = """
                SELECT customer_id
                FROM customer
                WHERE customer_id = ?
                FOR UPDATE
                """;

        String existingLoginSql = """
                SELECT user_id
                FROM auth_users
                WHERE customer_id = ?
                LIMIT 1
                """;

        String insertSql = """
                INSERT INTO auth_users
                    (full_name, email, password_hash,
                     role, customer_id, is_active)
                SELECT full_name, email, ?, 'CUSTOMER',
                       customer_id, TRUE
                FROM customer
                WHERE customer_id = ?
                """;

        try (Connection connection = Database.getConnection()) {

            connection.setAutoCommit(false);

            try {

                // Lock and verify customer.
                try (PreparedStatement statement =
                             connection.prepareStatement(lockCustomerSql)) {

                    statement.setLong(1, customerId);

                    try (ResultSet result = statement.executeQuery()) {

                        if (!result.next()) {
                            throw new IllegalArgumentException(
                                    "Customer not found."
                            );
                        }
                    }
                }

                // Check whether login already exists.
                try (PreparedStatement statement =
                             connection.prepareStatement(existingLoginSql)) {

                    statement.setLong(1, customerId);

                    try (ResultSet result = statement.executeQuery()) {

                        if (result.next()) {
                            throw new IllegalArgumentException(
                                    "This customer already has a login account."
                            );
                        }
                    }
                }

                long userId;

                try (PreparedStatement statement =
                             connection.prepareStatement(
                                     insertSql,
                                     Statement.RETURN_GENERATED_KEYS)) {

                    statement.setString(1, passwordHash);
                    statement.setLong(2, customerId);

                    if (statement.executeUpdate() != 1) {
                        throw new SQLException(
                                "Customer login creation failed."
                        );
                    }

                    try (ResultSet keys = statement.getGeneratedKeys()) {

                        if (!keys.next()) {
                            throw new SQLException(
                                    "User ID was not generated."
                            );
                        }

                        userId = keys.getLong(1);
                    }
                }

                AuthUser user = findUserById(
                        connection,
                        userId
                );

                connection.commit();

                return user;

            } catch (SQLException | RuntimeException exception) {

                connection.rollback();
                throw exception;

            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    // =====================================================
    // CREATE CUSTOMER + ACCOUNT + LOGIN
    // LOGIN REMAINS INACTIVE UNTIL OTP VERIFICATION
    // =====================================================

    public AuthUser createCustomerWithAccount(
            String fullName,
            String email,
            String passwordHash,
            String accountNo,
            String accountType) throws SQLException {

        String customerSql = """
                INSERT INTO customer (full_name, email)
                VALUES (?, ?)
                """;

        String accountSql = """
                INSERT INTO account
                    (account_no, customer_id, account_type, balance, status)
                VALUES (?, ?, ?, 0.00, 'ACTIVE')
                """;

        String authSql = """
                INSERT INTO auth_users
                    (full_name, email, password_hash,
                     role, customer_id, is_active)
                VALUES (?, ?, ?, 'CUSTOMER', ?, FALSE)
                """;

        try (Connection connection = Database.getConnection()) {

            connection.setAutoCommit(false);

            try {

                // 1. Create customer.
                long customerId = insertCustomer(
                        connection,
                        customerSql,
                        fullName,
                        email
                );

                // 2. Create bank account.
                try (PreparedStatement statement =
                             connection.prepareStatement(accountSql)) {

                    statement.setString(1, accountNo);
                    statement.setLong(2, customerId);
                    statement.setString(3, accountType);

                    if (statement.executeUpdate() != 1) {
                        throw new SQLException(
                                "Bank account creation failed."
                        );
                    }
                }

                // 3. Create INACTIVE customer login.
                long userId = insertAuthUser(
                        connection,
                        authSql,
                        fullName,
                        email,
                        passwordHash,
                        customerId
                );

                // 4. Retrieve created user.
                AuthUser user = findUserById(
                        connection,
                        userId
                );

                connection.commit();

                return user;

            } catch (SQLException | RuntimeException exception) {

                connection.rollback();
                throw exception;

            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    // =====================================================
    // INSERT CUSTOMER
    // =====================================================

    private long insertCustomer(
            Connection connection,
            String sql,
            String fullName,
            String email) throws SQLException {

        try (PreparedStatement statement =
                     connection.prepareStatement(
                             sql,
                             Statement.RETURN_GENERATED_KEYS)) {

            statement.setString(1, fullName);
            statement.setString(2, email);

            if (statement.executeUpdate() != 1) {
                throw new SQLException(
                        "Customer creation failed."
                );
            }

            try (ResultSet keys = statement.getGeneratedKeys()) {

                if (!keys.next()) {
                    throw new SQLException(
                            "Customer ID was not generated."
                    );
                }

                return keys.getLong(1);
            }
        }
    }

    // =====================================================
    // INSERT AUTH USER
    // =====================================================

    private long insertAuthUser(
            Connection connection,
            String sql,
            String fullName,
            String email,
            String passwordHash,
            long customerId) throws SQLException {

        try (PreparedStatement statement =
                     connection.prepareStatement(
                             sql,
                             Statement.RETURN_GENERATED_KEYS)) {

            statement.setString(1, fullName);
            statement.setString(2, email);
            statement.setString(3, passwordHash);
            statement.setLong(4, customerId);

            if (statement.executeUpdate() != 1) {
                throw new SQLException(
                        "Login account creation failed."
                );
            }

            try (ResultSet keys = statement.getGeneratedKeys()) {

                if (!keys.next()) {
                    throw new SQLException(
                            "User ID was not generated."
                    );
                }

                return keys.getLong(1);
            }
        }
    }

    // =====================================================
    // FIND USER USING EXISTING CONNECTION
    // =====================================================

    private AuthUser findUserById(
            Connection connection,
            long userId) throws SQLException {

        String sql = """
                SELECT user_id, full_name, email, password_hash,
                       role, customer_id, is_active
                FROM auth_users
                WHERE user_id = ?
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, userId);

            try (ResultSet result = statement.executeQuery()) {

                if (!result.next()) {
                    throw new SQLException(
                            "Created user could not be retrieved."
                    );
                }

                return mapUser(result);
            }
        }
    }

    // =====================================================
    // MAP DATABASE RESULT TO AUTH USER
    // =====================================================

    private AuthUser mapUser(ResultSet result)
            throws SQLException {

        long customerIdValue = result.getLong("customer_id");

        Long customerId = result.wasNull()
                ? null
                : customerIdValue;

        return new AuthUser(
                result.getLong("user_id"),
                result.getString("full_name"),
                result.getString("email"),
                result.getString("password_hash"),
                result.getString("role"),
                customerId,
                result.getBoolean("is_active")
        );
    }
}
