
package com.kashish.bank;

import com.kashish.bank.config.Database;
import com.kashish.bank.exception.DuplicateTransactionException;
import com.kashish.bank.exception.InsufficientBalanceException;
import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionType;
import com.kashish.bank.service.TransactionProcessor;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class DuplicateTransactionIntegrationTest {

    private static final String ACCOUNT = "BENCH-CREDIT";

    @Autowired
    private TransactionProcessor processor;

    private BigDecimal originalBalance;

    @BeforeEach
    void setUp() throws Exception {
        originalBalance = getBalance();
        setBalance(new BigDecimal("100.00"));
    }

    @AfterEach
    void tearDown() throws Exception {
        if (originalBalance != null) {
            setBalance(originalBalance);
        }
    }

    @Test
    void shouldRejectReusedSuccessfulTransactionId() throws Exception {

        String transactionId = "DUP-SUCCESS-" + UUID.randomUUID();

        TransactionRequest request = new TransactionRequest(
                transactionId,
                null,
                ACCOUNT,
                new BigDecimal("10.00"),
                TransactionType.DEPOSIT
        );

        processor.process(request);

        BigDecimal balanceAfterFirstRequest = getBalance();

        assertThrows(
                DuplicateTransactionException.class,
                () -> processor.process(request)
        );

        assertEquals(
                balanceAfterFirstRequest,
                getBalance(),
                "Balance must not change after a duplicate request"
        );

        assertEquals(
                1,
                countRecords("transactions", transactionId)
        );

        assertEquals(
                0,
                countRecords("failed_transaction", transactionId)
        );
    }

    @Test
    void shouldRejectReusedFailedTransactionId() throws Exception {

        String transactionId = "DUP-FAILED-" + UUID.randomUUID();

        setBalance(new BigDecimal("5.00"));

        TransactionRequest request = new TransactionRequest(
                transactionId,
                ACCOUNT,
                null,
                new BigDecimal("10.00"),
                TransactionType.WITHDRAWAL
        );

        assertThrows(
                InsufficientBalanceException.class,
                () -> processor.process(request)
        );

        assertEquals(
                1,
                countRecords("failed_transaction", transactionId)
        );

        BigDecimal balanceAfterFailure = getBalance();

        assertThrows(
                DuplicateTransactionException.class,
                () -> processor.process(request)
        );

        assertEquals(
                balanceAfterFailure,
                getBalance(),
                "Balance must remain unchanged after retrying a failed transaction"
        );

        assertEquals(
                1,
                countRecords("failed_transaction", transactionId)
        );
    }

    @Test
    void shouldPreventConcurrentDuplicateTransactionExecution()
            throws Exception {

        String transactionId = "DUP-CONCURRENT-" + UUID.randomUUID();

        TransactionRequest request = new TransactionRequest(
                transactionId,
                null,
                ACCOUNT,
                new BigDecimal("10.00"),
                TransactionType.DEPOSIT
        );

        BigDecimal initialBalance = getBalance();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch startSignal = new CountDownLatch(1);

        try {
            Future<Boolean> firstRequest = executor.submit(() -> {
                startSignal.await();

                try {
                    processor.process(request);
                    return true;
                } catch (DuplicateTransactionException exception) {
                    return false;
                }
            });

            Future<Boolean> secondRequest = executor.submit(() -> {
                startSignal.await();

                try {
                    processor.process(request);
                    return true;
                } catch (DuplicateTransactionException exception) {
                    return false;
                }
            });

            startSignal.countDown();

            boolean firstSucceeded = firstRequest.get();
            boolean secondSucceeded = secondRequest.get();

            int successCount =
                    (firstSucceeded ? 1 : 0)
                    + (secondSucceeded ? 1 : 0);

            assertEquals(
                    1,
                    successCount,
                    "Exactly one concurrent request must succeed"
            );

            assertEquals(
                    initialBalance.add(new BigDecimal("10.00")),
                    getBalance(),
                    "Balance must increase only once"
            );

            assertEquals(
                    1,
                    countRecords("transactions", transactionId),
                    "Only one successful transaction record must exist"
            );

            assertEquals(
                    0,
                    countRecords("failed_transaction", transactionId),
                    "Duplicate request must not create another failure record"
            );

        } finally {
            executor.shutdownNow();
        }
    }

    private BigDecimal getBalance() throws Exception {

        String sql = """
                SELECT balance
                FROM account
                WHERE account_no = ?
                """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, ACCOUNT);

            try (ResultSet resultSet = statement.executeQuery()) {

                if (resultSet.next()) {
                    return resultSet.getBigDecimal("balance");
                }

                throw new IllegalStateException(
                        "Test account not found: " + ACCOUNT
                );
            }
        }
    }

    private void setBalance(BigDecimal balance) throws Exception {

        String sql = """
                UPDATE account
                SET balance = ?
                WHERE account_no = ?
                """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setBigDecimal(1, balance);
            statement.setString(2, ACCOUNT);

            int updatedRows = statement.executeUpdate();

            if (updatedRows != 1) {
                throw new IllegalStateException(
                        "Could not update test account: " + ACCOUNT
                );
            }
        }
    }

    private int countRecords(String table, String transactionId)
            throws Exception {

        if (!table.equals("transactions")
                && !table.equals("failed_transaction")) {
            throw new IllegalArgumentException("Invalid table name");
        }

        String sql = "SELECT COUNT(*) FROM " + table
                + " WHERE transaction_id = ?";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, transactionId);

            try (ResultSet resultSet = statement.executeQuery()) {

                if (resultSet.next()) {
                    return resultSet.getInt(1);
                }

                return 0;
            }
        }
    }
}
