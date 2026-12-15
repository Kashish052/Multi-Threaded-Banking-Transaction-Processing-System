
package com.kashish.bank;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

import com.kashish.bank.config.Database;
import com.kashish.bank.exception.DuplicateTransactionException;
import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionType;
import com.kashish.bank.service.TransactionProcessor;

@SpringBootTest
class DuplicateTransactionAuditIntegrationTest {

    private static final String ACCOUNT = "BENCH-CREDIT";

     
            @Autowired
        private TransactionProcessor processor;
    @Test
    void shouldAuditRejectedDuplicateTransaction() throws Exception {

        String transactionId =
                "DUPLICATE-AUDIT-" + UUID.randomUUID();

        BigDecimal originalBalance = getBalance();

        try {
            TransactionRequest request = new TransactionRequest(
                    transactionId,
                    null,
                    ACCOUNT,
                    new BigDecimal("10.00"),
                    TransactionType.DEPOSIT
            );

            // First attempt should succeed.
            processor.process(request);

            // Reusing the same ID should be rejected.
            assertThrows(
                    DuplicateTransactionException.class,
                    () -> processor.process(request)
            );

            assertEquals(
                    1,
                    countRecords(
                            "transaction_audit",
                            transactionId,
                            "REJECTED"
                    ),
                    "Duplicate attempt should have a REJECTED audit record"
            );

            assertEquals(
                    0,
                    countRecords(
                            "failed_transaction",
                            transactionId,
                            null
                    ),
                    "Duplicate attempt should not create another failure record"
            );

            assertEquals(
                    1,
                    countRecords(
                            "transactions",
                            transactionId,
                            null
                    ),
                    "Only one successful transaction should exist"
            );

        } finally {
            setBalance(originalBalance);
        }
    }

    private int countRecords(
            String table,
            String transactionId,
            String status) throws Exception {

        String sql = "SELECT COUNT(*) FROM " + table
                + " WHERE transaction_id = ?"
                + (status == null ? "" : " AND status = ?");

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, transactionId);

            if (status != null) {
                statement.setString(2, status);
            }

            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        }
    }

    private BigDecimal getBalance() throws Exception {

        String sql =
                "SELECT balance FROM account WHERE account_no = ?";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, ACCOUNT);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new IllegalStateException(
                            "Test account not found: " + ACCOUNT);
                }

                return resultSet.getBigDecimal("balance");
            }
        }
    }

    private void setBalance(BigDecimal balance) throws Exception {

        String sql =
                "UPDATE account SET balance = ? WHERE account_no = ?";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setBigDecimal(1, balance);
            statement.setString(2, ACCOUNT);

            if (statement.executeUpdate() != 1) {
                throw new IllegalStateException(
                        "Could not restore test account balance");
            }
        }
    }
}
