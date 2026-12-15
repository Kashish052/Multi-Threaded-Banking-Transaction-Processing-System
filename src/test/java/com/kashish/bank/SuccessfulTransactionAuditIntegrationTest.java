
package com.kashish.bank;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.kashish.bank.config.Database;
import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionType;
import com.kashish.bank.service.TransactionProcessor;

@SpringBootTest
class SuccessfulTransactionAuditIntegrationTest {

    private static final String ACCOUNT = "BENCH-CREDIT";

    @Autowired
    private TransactionProcessor processor;

    @Test
    void shouldCreateAuditRecordForSuccessfulTransaction()
            throws Exception {

        String transactionId =
                "SUCCESS-AUDIT-" + UUID.randomUUID();

        BigDecimal originalBalance = getBalance();

        try {
            TransactionRequest request = new TransactionRequest(
                    transactionId,
                    null,
                    ACCOUNT,
                    new BigDecimal("10.00"),
                    TransactionType.DEPOSIT
            );

            var result = processor.process(request);

            assertNotNull(result);
            assertEquals("SUCCESS", result.status().name());

            try (Connection connection = Database.getConnection();
                 PreparedStatement statement =
                         connection.prepareStatement(
                                 "SELECT transaction_type, status, reason, thread_name " +
                                 "FROM transaction_audit WHERE transaction_id = ?")) {

                statement.setString(1, transactionId);

                try (ResultSet resultSet = statement.executeQuery()) {

                    assertTrue(
                            resultSet.next(),
                            "Audit record should exist for successful transaction"
                    );

                    assertEquals(
                            "DEPOSIT",
                            resultSet.getString("transaction_type")
                    );

                    assertEquals(
                            "SUCCESS",
                            resultSet.getString("status")
                    );

                    assertNotNull(resultSet.getString("reason"));
                    assertNotNull(resultSet.getString("thread_name"));

                    assertTrue(
                            !resultSet.getString("reason").isBlank()
                    );

                    assertTrue(
                            !resultSet.getString("thread_name").isBlank()
                    );
                }
            }

        } finally {
            setBalance(originalBalance);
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
