
package com.kashish.bank;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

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
class AccountLockingIntegrationTest {

    private static final String ACCOUNT = "BENCH-CREDIT";
    private static final int THREAD_COUNT = 20;
    private static final BigDecimal DEPOSIT_AMOUNT =
            new BigDecimal("1.00");

    @Autowired
    private TransactionProcessor processor;

    @Test
    void shouldPreserveAllBalanceUpdatesDuringConcurrentDeposits()
            throws Exception {

        BigDecimal balanceBefore = getBalance();

        CountDownLatch ready = new CountDownLatch(THREAD_COUNT);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor =
                Executors.newFixedThreadPool(THREAD_COUNT);

        List<Future<?>> results = new ArrayList<>();
        List<String> failures = new ArrayList<>();

        try {
            for (int i = 0; i < THREAD_COUNT; i++) {

                TransactionRequest request = new TransactionRequest(
                        "LOCK-TEST-" + UUID.randomUUID(),
                        null,
                        ACCOUNT,
                        DEPOSIT_AMOUNT,
                        TransactionType.DEPOSIT
                );

                results.add(executor.submit(() -> {
                    ready.countDown();

                    if (!start.await(30, TimeUnit.SECONDS)) {
                        throw new TimeoutException(
                                "Workers were not released in time"
                        );
                    }

                    return processor.process(request);
                }));
            }

            assertTrue(
                    ready.await(30, TimeUnit.SECONDS),
                    "Not all workers became ready"
            );

            start.countDown();

            for (Future<?> result : results) {
                try {
                    assertNotNull(
                            result.get(60, TimeUnit.SECONDS),
                            "Concurrent deposit returned null"
                    );
                } catch (ExecutionException | TimeoutException exception) {
                    failures.add(exception.toString());
                }
            }

        } finally {
            start.countDown();
            executor.shutdown();

            if (!executor.awaitTermination(15, TimeUnit.SECONDS)) {
                executor.shutdownNow();

                assertTrue(
                        executor.awaitTermination(15, TimeUnit.SECONDS),
                        "Worker threads did not terminate"
                );
            }
        }

        assertTrue(
                failures.isEmpty(),
                "Concurrent deposit failures: " + failures
        );

        BigDecimal balanceAfter = getBalance();

        BigDecimal expectedBalance = balanceBefore.add(
                DEPOSIT_AMOUNT.multiply(
                        BigDecimal.valueOf(THREAD_COUNT)
                )
        );

        assertEquals(
                0,
                expectedBalance.compareTo(balanceAfter),
                "Account balance should include all concurrent deposits"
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
}
