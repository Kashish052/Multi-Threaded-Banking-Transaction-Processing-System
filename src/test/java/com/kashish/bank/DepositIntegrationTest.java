
package com.kashish.bank;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;


import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

import com.kashish.bank.config.Database;
import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionType;
import com.kashish.bank.service.TransactionProcessor;
@SpringBootTest
class DepositIntegrationTest {

    @Autowired
    private TransactionProcessor processor;

    @Test
    void shouldDepositMoneyIntoAccount() throws Exception {
        String accountNumber = "BENCH-CREDIT";
        BigDecimal amount = new BigDecimal("10.00");

        BigDecimal initialBalance = getBalance(accountNumber);

        TransactionRequest request = new TransactionRequest(
                "DEPOSIT-" + UUID.randomUUID(),
                null,
                accountNumber,
                amount,
                TransactionType.DEPOSIT
        );

        processor.process(request);

        BigDecimal updatedBalance = getBalance(accountNumber);

        assertEquals(
                0,
                updatedBalance.compareTo(initialBalance.add(amount)),
                "Account balance should increase by 10.00"
        );
    }

    private BigDecimal getBalance(String accountNumber) throws Exception {
        String sql = "SELECT balance FROM account WHERE account_no = ?";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, accountNumber);

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new IllegalStateException("Account not found: " + accountNumber);
                }

                return result.getBigDecimal("balance");
            }
        }
    }
}
