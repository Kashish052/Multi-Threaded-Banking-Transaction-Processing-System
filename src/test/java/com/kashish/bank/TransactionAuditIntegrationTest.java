
package com.kashish.bank;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.kashish.bank.config.Database;
import com.kashish.bank.exception.InsufficientBalanceException;
import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionType;
import com.kashish.bank.service.TransactionProcessor;
@SpringBootTest
class TransactionAuditIntegrationTest {

    private static final String ACCOUNT = "BENCH-INSUFFICIENT";

        
            @Autowired
        private TransactionProcessor processor;

    @Test
    void shouldCreateAuditRecordForFailedTransaction() throws Exception {

        String transactionId = "AUDIT-TEST-" + UUID.randomUUID();

        BigDecimal balance = getBalance();

        TransactionRequest request = new TransactionRequest(
                transactionId,
                ACCOUNT,
                null,
                balance.add(new BigDecimal("100.00")),
                TransactionType.WITHDRAWAL
        );

        assertThrowsInsufficientBalance(request);

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT status, reason, thread_name " +
                     "FROM transaction_audit WHERE transaction_id = ?")) {

            statement.setString(1, transactionId);

            try (ResultSet resultSet = statement.executeQuery()) {

                assertTrue(
                        resultSet.next(),
                        "Audit record should exist for failed transaction"
                );

                assertEquals("FAILED", resultSet.getString("status"));

                assertNotNull(resultSet.getString("reason"));
                assertNotNull(resultSet.getString("thread_name"));

                assertTrue(
                        resultSet.getString("reason").length() > 0
                );

                assertTrue(
                        resultSet.getString("thread_name").length() > 0
                );
            }
        }
    }

    private void assertThrowsInsufficientBalance(
            TransactionRequest request) throws Exception {

        org.junit.jupiter.api.Assertions.assertThrows(
                InsufficientBalanceException.class,
                () -> processor.process(request)
        );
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
}
