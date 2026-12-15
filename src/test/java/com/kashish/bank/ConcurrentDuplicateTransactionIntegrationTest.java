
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.kashish.bank.config.Database;
import com.kashish.bank.exception.DuplicateTransactionException;
import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionType;
import com.kashish.bank.service.TransactionProcessor;

@SpringBootTest
class ConcurrentDuplicateTransactionIntegrationTest {

    private static final String ACCOUNT = "BENCH-CREDIT";
    private static final int THREADS = 10;
    private static final BigDecimal AMOUNT = new BigDecimal("10.00");

    @Autowired
    private TransactionProcessor processor;
    @Test
    void shouldProcessOnlyOneRequestWhenTransactionIdIsSubmittedConcurrently()
            throws Exception {

        BigDecimal originalBalance = getBalance();

        String transactionId = "CONCURRENT-DUP-" + UUID.randomUUID();

        TransactionRequest request = new TransactionRequest(
                transactionId,
                null,
                ACCOUNT,
                AMOUNT,
                TransactionType.DEPOSIT
        );

        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch start = new CountDownLatch(1);

        try {
            List<Future<Boolean>> results = new ArrayList<>();

            for (int i = 0; i < THREADS; i++) {
                results.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();

                    try {
                        processor.process(request);
                        return true;
                    } catch (DuplicateTransactionException exception) {
                        return false;
                    }
                }));
            }

            ready.await();
            start.countDown();

            int successful = 0;
            int duplicates = 0;

            for (Future<Boolean> result : results) {
                if (result.get()) {
                    successful++;
                } else {
                    duplicates++;
                }
            }

            assertEquals(1, successful,
                    "Exactly one request should succeed");

            assertEquals(THREADS - 1, duplicates,
                    "All remaining requests should be rejected as duplicates");

            assertEquals(
                    originalBalance.add(AMOUNT),
                    getBalance(),
                    "The account should be credited only once"
            );

        } finally {
            executor.shutdownNow();
            setBalance(originalBalance);
        }
    }

    private BigDecimal getBalance() throws Exception {
        String sql = "SELECT balance FROM account WHERE account_no = ?";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, ACCOUNT);

            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalStateException("Test account not found");
                }
                return rs.getBigDecimal("balance");
            }
        }
    }

    private void setBalance(BigDecimal balance) throws Exception {
        String sql = "UPDATE account SET balance = ? WHERE account_no = ?";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setBigDecimal(1, balance);
            statement.setString(2, ACCOUNT);
            statement.executeUpdate();
        }
    }
}
