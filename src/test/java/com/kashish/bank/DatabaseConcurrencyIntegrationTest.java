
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.kashish.bank.config.Database;
import com.kashish.bank.exception.InsufficientBalanceException;
import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionResult;
import com.kashish.bank.model.TransactionStatus;
import com.kashish.bank.model.TransactionType;
import com.kashish.bank.service.TransactionProcessor;
@SpringBootTest
class DatabaseConcurrencyIntegrationTest {

    private static final String ACCOUNT = "BENCH-CONCURRENCY";
    private static final int ITERATIONS = 50;

    private static final BigDecimal INITIAL_BALANCE =
            new BigDecimal("10000.00");


        @Autowired
        private TransactionProcessor processor;

    @Test
    void onlyOneConcurrentWithdrawalCanSucceedRepeatedly()
            throws Exception {

        for (int iteration = 1; iteration <= ITERATIONS; iteration++) {

            resetBalance(ACCOUNT);

            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch start = new CountDownLatch(1);

            try {
                Future<Boolean> withdrawal7000 = pool.submit(() ->
                        withdraw(processor, ACCOUNT, "7000.00", start));

                Future<Boolean> withdrawal5000 = pool.submit(() ->
                        withdraw(processor, ACCOUNT, "5000.00", start));

                start.countDown();

                boolean firstSucceeded = withdrawal7000.get();
                boolean secondSucceeded = withdrawal5000.get();

                int successCount = (firstSucceeded ? 1 : 0)
                        + (secondSucceeded ? 1 : 0);

                BigDecimal finalBalance = getBalance(ACCOUNT);

                assertEquals(
                        1,
                        successCount,
                        "Exactly one withdrawal must succeed in iteration "
                                + iteration
                );

                assertTrue(
                        finalBalance.compareTo(BigDecimal.ZERO) >= 0,
                        "Balance must never be negative in iteration "
                                + iteration
                );

                assertTrue(
                        finalBalance.compareTo(new BigDecimal("3000.00")) == 0
                        || finalBalance.compareTo(new BigDecimal("5000.00")) == 0,
                        "Unexpected final balance in iteration "
                                + iteration + ": " + finalBalance
                );

            } finally {
                pool.shutdownNow();
            }
        }

        System.out.println(
                "Concurrency integration test completed successfully: "
                        + ITERATIONS + " iterations"
        );
    }

    private boolean withdraw(
            TransactionProcessor processor,
            String account,
            String amount,
            CountDownLatch start) throws Exception {

        start.await();

        TransactionRequest request = new TransactionRequest(
                "CONC-" + UUID.randomUUID(),
                account,
                null,
                new BigDecimal(amount),
                TransactionType.WITHDRAWAL
        );

        try {
            TransactionResult result = processor.process(request);
            return result.status() == TransactionStatus.SUCCESS;

        } catch (InsufficientBalanceException exception) {
            return false;
        }
    }

    private void resetBalance(String account) throws Exception {

        String sql = """
                UPDATE account
                SET balance = ?
                WHERE account_no = ?
                AND status = 'ACTIVE'
                """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setBigDecimal(1, INITIAL_BALANCE);
            statement.setString(2, account);

            assertEquals(
                    1,
                    statement.executeUpdate(),
                    "Concurrency test account must exist and be active"
            );
        }
    }

    private BigDecimal getBalance(String account) throws Exception {

        String sql = """
                SELECT balance
                FROM account
                WHERE account_no = ?
                """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, account);

            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                return result.getBigDecimal("balance");
            }
        }
    }
}
