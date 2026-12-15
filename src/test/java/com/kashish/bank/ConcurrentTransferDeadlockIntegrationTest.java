
package com.kashish.bank;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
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
class ConcurrentTransferDeadlockIntegrationTest {

    private static final String ACCOUNT_A = "BENCH-CREDIT";
    private static final String ACCOUNT_B = "BENCH-RECEIVER";

    private static final int THREAD_COUNT = 10;

    private static final BigDecimal TRANSFER_AMOUNT =
            new BigDecimal("1.00");

                
    @Autowired
    private TransactionProcessor processor;

    @Test
    void shouldCompleteOppositeDirectionTransfersWithoutDeadlock()
            throws Exception {

        BigDecimal accountABefore = getBalance(ACCOUNT_A);
        BigDecimal accountBBefore = getBalance(ACCOUNT_B);



        CountDownLatch ready = new CountDownLatch(THREAD_COUNT);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor =
                Executors.newFixedThreadPool(THREAD_COUNT);

        List<Future<?>> results = new ArrayList<>();

        try {

            for (int i = 0; i < THREAD_COUNT; i++) {

                final boolean forward = i % 2 == 0;

                String source = forward ? ACCOUNT_A : ACCOUNT_B;
                String destination = forward ? ACCOUNT_B : ACCOUNT_A;

                TransactionRequest request = new TransactionRequest(
                        "DEADLOCK-TEST-" + UUID.randomUUID(),
                        source,
                        destination,
                        TRANSFER_AMOUNT,
                        TransactionType.TRANSFER
                );

                Future<?> result = executor.submit(() -> {

                    ready.countDown();
                    start.await();

                    return processor.process(request);
                });

                results.add(result);
            }

            ready.await();
            start.countDown();

            for (Future<?> result : results) {
                assertNotNull(
                        result.get(),
                        "Transfer should complete without deadlock"
                );
            }

        } finally {
            executor.shutdownNow();
        }

        BigDecimal accountAAfter = getBalance(ACCOUNT_A);
        BigDecimal accountBAfter = getBalance(ACCOUNT_B);

        // Five transfers in each direction produce zero net change.
        assertEquals(
                0,
                accountABefore.compareTo(accountAAfter),
                "Account A balance should remain unchanged"
        );

        assertEquals(
                0,
                accountBBefore.compareTo(accountBAfter),
                "Account B balance should remain unchanged"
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
