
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
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;


import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

import com.kashish.bank.config.Database;
import com.kashish.bank.exception.InsufficientBalanceException;
import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionType;
import com.kashish.bank.service.TransactionProcessor;
@SpringBootTest
class ConcurrentWithdrawalIntegrationTest {

    private static final String ACCOUNT = "BENCH-WITHDRAWAL";

    private static final int THREAD_COUNT = 20;

    private static final BigDecimal INITIAL_BALANCE =
            new BigDecimal("1000.00");

    private static final BigDecimal WITHDRAWAL_AMOUNT =
            new BigDecimal("100.00");
            
            @Autowired
        private TransactionProcessor processor;

    @Test
    void shouldPreventOverdraftDuringConcurrentWithdrawals()
            throws Exception {

        BigDecimal originalBalance = getBalance();

        setBalance(INITIAL_BALANCE);


        CountDownLatch ready = new CountDownLatch(THREAD_COUNT);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor =
                Executors.newFixedThreadPool(THREAD_COUNT);

        AtomicInteger successfulWithdrawals = new AtomicInteger();
        AtomicInteger rejectedWithdrawals = new AtomicInteger();

        List<Future<?>> results = new ArrayList<>();

        try {

            for (int i = 0; i < THREAD_COUNT; i++) {

                TransactionRequest request = new TransactionRequest(
                        "CONCURRENT-WITHDRAWAL-" + UUID.randomUUID(),
                        ACCOUNT,
                        null,
                        WITHDRAWAL_AMOUNT,
                        TransactionType.WITHDRAWAL
                );

                Future<?> result = executor.submit(() -> {

                    ready.countDown();
                    start.await();

                    try {
                        processor.process(request);
                        successfulWithdrawals.incrementAndGet();

                    } catch (InsufficientBalanceException exception) {
                        rejectedWithdrawals.incrementAndGet();
                    }

                    return null;
                });

                results.add(result);
            }

            ready.await();
            start.countDown();

            for (Future<?> result : results) {
                result.get();
            }

            // Read the balance BEFORE restoring the original value.
            BigDecimal finalBalance = getBalance();

            assertEquals(
                    10,
                    successfulWithdrawals.get(),
                    "Exactly 10 withdrawals should succeed"
            );

            assertEquals(
                    10,
                    rejectedWithdrawals.get(),
                    "Exactly 10 withdrawals should be rejected"
            );

            assertEquals(
                    0,
                    BigDecimal.ZERO.compareTo(finalBalance),
                    "Account balance must be zero after successful withdrawals"
            );

        } finally {

            executor.shutdownNow();

            // Restore the original account balance.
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
                            "Account not found: " + ACCOUNT
                    );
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

            int updatedRows = statement.executeUpdate();

            if (updatedRows != 1) {
                throw new IllegalStateException(
                        "Could not update test account balance"
                );
            }
        }
    }
}
