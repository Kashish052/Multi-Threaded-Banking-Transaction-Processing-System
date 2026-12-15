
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
import org.junit.jupiter.api.Test;

import com.kashish.bank.config.Database;
import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionType;
import com.kashish.bank.service.TransactionProcessor;
@SpringBootTest
class TransferIntegrationTest {

        @Autowired
        private TransactionProcessor processor;
    @Test
    void shouldTransferMoneyBetweenAccounts() throws Exception {

        String sourceAccount = "BENCH-CREDIT";
        String destinationAccount = "BENCH-RECEIVER";
        BigDecimal transferAmount = new BigDecimal("3.00");

        BigDecimal sourceBefore = getBalance(sourceAccount);
        BigDecimal destinationBefore = getBalance(destinationAccount);

        TransactionRequest request = new TransactionRequest(
                "TRANSFER-" + UUID.randomUUID(),
                sourceAccount,
                destinationAccount,
                transferAmount,
                TransactionType.TRANSFER
        );


        var result = processor.process(request);

        BigDecimal sourceAfter = getBalance(sourceAccount);
        BigDecimal destinationAfter = getBalance(destinationAccount);

        assertNotNull(result);
        assertEquals(
                sourceBefore.subtract(transferAmount),
                sourceAfter
        );
        assertEquals(
                destinationBefore.add(transferAmount),
                destinationAfter
        );
    }

    private BigDecimal getBalance(String accountNumber) throws Exception {

        String sql = "SELECT balance FROM account WHERE account_no = ?";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, accountNumber);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new IllegalStateException("Account not found");
                }

                return resultSet.getBigDecimal("balance");
            }
        }
    }
}
