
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
class TransferAtomicityIntegrationTest {

    private static final String SOURCE_ACCOUNT = "BENCH-INSUFFICIENT";
    private static final String DESTINATION_ACCOUNT = "BENCH-RECEIVER";

            @Autowired
        private TransactionProcessor processor;
    @Test
    void shouldKeepBothAccountsUnchangedWhenTransferFails()
            throws Exception {

        BigDecimal sourceBefore = getBalance(SOURCE_ACCOUNT);
        BigDecimal destinationBefore = getBalance(DESTINATION_ACCOUNT);

        BigDecimal transferAmount =
                sourceBefore.add(new BigDecimal("1000.00"));

        TransactionRequest request = new TransactionRequest(
                "ATOMICITY-TEST-" + UUID.randomUUID(),
                SOURCE_ACCOUNT,
                DESTINATION_ACCOUNT,
                transferAmount,
                TransactionType.TRANSFER
        );


        assertThrows(
                InsufficientBalanceException.class,
                () -> processor.process(request)
        );

        BigDecimal sourceAfter = getBalance(SOURCE_ACCOUNT);
        BigDecimal destinationAfter = getBalance(DESTINATION_ACCOUNT);

        assertEquals(
                0,
                sourceBefore.compareTo(sourceAfter),
                "Source account must remain unchanged after rollback"
        );

        assertEquals(
                0,
                destinationBefore.compareTo(destinationAfter),
                "Destination account must remain unchanged after rollback"
        );
    }

    private BigDecimal getBalance(String accountNumber) throws Exception {

        String sql =
                "SELECT balance FROM account WHERE account_no = ?";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, accountNumber);

            try (ResultSet resultSet = statement.executeQuery()) {

                if (!resultSet.next()) {
                    throw new IllegalStateException(
                            "Account not found: " + accountNumber
                    );
                }

                return resultSet.getBigDecimal("balance");
            }
        }
    }
}
