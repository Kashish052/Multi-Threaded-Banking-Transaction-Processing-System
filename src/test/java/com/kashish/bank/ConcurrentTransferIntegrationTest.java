
package com.kashish.bank;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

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
class ConcurrentTransferIntegrationTest {

    private static final String SOURCE_ACCOUNT = "BENCH-CREDIT";
    private static final String DESTINATION_ACCOUNT = "BENCH-RECEIVER";

    private static final BigDecimal FIRST_TRANSFER =
            new BigDecimal("10.00");

    private static final BigDecimal SECOND_TRANSFER =
            new BigDecimal("5.00");

            @Autowired
        private TransactionProcessor processor;
    @Test
    void shouldMaintainCorrectBalancesDuringConcurrentTransfers()
            throws Exception {

        // Capture initial account balances.
        BigDecimal sourceBalanceBefore =
                getBalance(SOURCE_ACCOUNT);

        BigDecimal destinationBalanceBefore =
                getBalance(DESTINATION_ACCOUNT);

        // Create two independent transfer requests.
        TransactionRequest firstRequest = new TransactionRequest(
                "CONCURRENT-TRANSFER-" + UUID.randomUUID(),
                SOURCE_ACCOUNT,
                DESTINATION_ACCOUNT,
                FIRST_TRANSFER,
                TransactionType.TRANSFER
        );

        TransactionRequest secondRequest = new TransactionRequest(
                "CONCURRENT-TRANSFER-" + UUID.randomUUID(),
                DESTINATION_ACCOUNT,
                SOURCE_ACCOUNT,
                SECOND_TRANSFER,
                TransactionType.TRANSFER
        );



        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        try {

            // First transfer: SOURCE_ACCOUNT -> DESTINATION_ACCOUNT
            Future<?> firstTransfer = executor.submit(() -> {

                ready.countDown();
                start.await();

                return processor.process(firstRequest);
            });

            // Second transfer: DESTINATION_ACCOUNT -> SOURCE_ACCOUNT
            Future<?> secondTransfer = executor.submit(() -> {

                ready.countDown();
                start.await();

                return processor.process(secondRequest);
            });

            // Wait until both threads are ready.
            ready.await();

            // Release both threads at approximately the same time.
            start.countDown();

            // Both transactions must complete successfully.
            assertNotNull(firstTransfer.get());
            assertNotNull(secondTransfer.get());

        } finally {

            executor.shutdownNow();
        }

        // Read final balances.
        BigDecimal sourceBalanceAfter =
                getBalance(SOURCE_ACCOUNT);

        BigDecimal destinationBalanceAfter =
                getBalance(DESTINATION_ACCOUNT);

        // Expected source balance:
        // Initial balance - 10 + 5
        BigDecimal expectedSourceBalance =
                sourceBalanceBefore
                        .subtract(FIRST_TRANSFER)
                        .add(SECOND_TRANSFER);

        // Expected destination balance:
        // Initial balance + 10 - 5
        BigDecimal expectedDestinationBalance =
                destinationBalanceBefore
                        .add(FIRST_TRANSFER)
                        .subtract(SECOND_TRANSFER);

        // Verify both account balances.
        assertEquals(
                0,
                expectedSourceBalance.compareTo(sourceBalanceAfter),
                "Source account balance is incorrect after concurrent transfers"
        );

        assertEquals(
                0,
                expectedDestinationBalance.compareTo(destinationBalanceAfter),
                "Destination account balance is incorrect after concurrent transfers"
        );
    }

    /**
     * Retrieves the current balance of an account.
     */
    private BigDecimal getBalance(String accountNumber)
            throws Exception {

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
