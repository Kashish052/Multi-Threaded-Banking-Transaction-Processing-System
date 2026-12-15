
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
import com.kashish.bank.exception.InvalidTransactionException;
import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionType;
import com.kashish.bank.service.TransactionProcessor;

@SpringBootTest
class InactiveAccountIntegrationTest {

    private static final String ACCOUNT = "BENCH-CREDIT";

    @Autowired
    private TransactionProcessor processor;

    @Test
    void shouldRejectTransactionForFrozenAccount() throws Exception {

        verifyInactiveAccount("FROZEN");
    }

    @Test
    void shouldRejectTransactionForClosedAccount() throws Exception {

        verifyInactiveAccount("CLOSED");
    }

    private void verifyInactiveAccount(String status) throws Exception {

        String originalStatus = getAccountStatus();

        try {
            setAccountStatus(status);

            TransactionRequest request = new TransactionRequest(
                    status + "-TEST-" + UUID.randomUUID(),
                    null,
                    ACCOUNT,
                    new BigDecimal("10.00"),
                    TransactionType.DEPOSIT
            );

            assertThrows(
                    InvalidTransactionException.class,
                    () -> processor.process(request),
                    "Transactions should be rejected for " + status + " accounts"
            );

            assertEquals(status, getAccountStatus());

        } finally {
            setAccountStatus(originalStatus);
        }
    }

    private String getAccountStatus() throws Exception {

        String sql =
                "SELECT status FROM account WHERE account_no = ?";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, ACCOUNT);

            try (ResultSet resultSet = statement.executeQuery()) {

                if (!resultSet.next()) {
                    throw new IllegalStateException(
                            "Test account not found: " + ACCOUNT);
                }

                return resultSet.getString("status");
            }
        }
    }

    private void setAccountStatus(String status) throws Exception {

        String sql =
                "UPDATE account SET status = ? WHERE account_no = ?";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, status);
            statement.setString(2, ACCOUNT);

            int updated = statement.executeUpdate();

            if (updated != 1) {
                throw new IllegalStateException(
                        "Could not update test account status");
            }
        }
    }
}
