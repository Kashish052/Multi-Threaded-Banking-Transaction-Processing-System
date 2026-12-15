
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
import com.kashish.bank.exception.InsufficientBalanceException;
import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionType;
import com.kashish.bank.service.TransactionProcessor;

@SpringBootTest
class FailedTransactionPersistenceIntegrationTest {

    private static final String ACCOUNT = "BENCH-INSUFFICIENT";
    
            @Autowired
        private TransactionProcessor processor;

    @Test
    void shouldPersistFailedWithdrawalWithoutChangingBalance()
            throws Exception {

        String transactionId =
                "FAILED-PERSISTENCE-" + UUID.randomUUID();

        BigDecimal balanceBefore = getBalance();

        BigDecimal withdrawalAmount =
                balanceBefore.add(new BigDecimal("1000.00"));

        TransactionRequest request = new TransactionRequest(
                transactionId,
                ACCOUNT,
                null,
                withdrawalAmount,
                TransactionType.WITHDRAWAL
        );


        assertThrows(
                InsufficientBalanceException.class,
                () -> processor.process(request)
        );

        // Verify that the account balance was not changed.
        BigDecimal balanceAfter = getBalance();

        assertEquals(
                0,
                balanceBefore.compareTo(balanceAfter),
                "Failed withdrawal must not change the account balance"
        );

        // Verify that the failed transaction was persisted.
        assertEquals(
                1,
                countTransactionRecords(
                        "failed_transaction",
                        transactionId
                ),
                "Failed transaction should have one failure record"
        );

        // Verify that no successful transaction was recorded.
        assertEquals(
                0,
                countTransactionRecords(
                        "transactions",
                        transactionId
                ),
                "Failed transaction must not appear in successful transactions"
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
                            "Account not found: " + ACCOUNT
                    );
                }

                return resultSet.getBigDecimal("balance");
            }
        }
    }

    private int countTransactionRecords(
            String tableName,
            String transactionId) throws Exception {

        if (!tableName.equals("transactions")
                && !tableName.equals("failed_transaction")) {
            throw new IllegalArgumentException("Invalid table name");
        }

        String sql =
                "SELECT COUNT(*) FROM " + tableName
                        + " WHERE transaction_id = ?";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, transactionId);

            try (ResultSet resultSet = statement.executeQuery()) {

                resultSet.next();

                return resultSet.getInt(1);
            }
        }
    }
}
