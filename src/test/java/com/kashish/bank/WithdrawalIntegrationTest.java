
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.kashish.bank.config.Database;
import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionType;
import com.kashish.bank.service.TransactionProcessor;
@SpringBootTest
class WithdrawalIntegrationTest {

    private static final String ACCOUNT = "BENCH-WITHDRAWAL";

            @Autowired
        private TransactionProcessor processor;
    @BeforeEach
    void prepareAccount() throws Exception {
        String sql = """
                UPDATE account
                SET balance = 100.00, status = 'ACTIVE'
                WHERE account_no = ?
                """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, ACCOUNT);
            assertEquals(1, statement.executeUpdate());
        }
    }

    @Test
    void shouldWithdrawSuccessfully() throws Exception {

        BigDecimal initialBalance = getBalance();
        BigDecimal withdrawalAmount = new BigDecimal("4.00");

        TransactionRequest request = new TransactionRequest(
                "WITHDRAW-" + UUID.randomUUID(),
                ACCOUNT,
                null,
                withdrawalAmount,
                TransactionType.WITHDRAWAL
        );

        var result = processor.process(request);

        BigDecimal updatedBalance = getBalance();

        assertNotNull(result);
        assertEquals(
                initialBalance.subtract(withdrawalAmount),
                updatedBalance
        );
    }

    private BigDecimal getBalance() throws Exception {
        String sql = "SELECT balance FROM account WHERE account_no = ?";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, ACCOUNT);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new IllegalStateException("Account not found");
                }

                return resultSet.getBigDecimal("balance");
            }
        }
    }
}
