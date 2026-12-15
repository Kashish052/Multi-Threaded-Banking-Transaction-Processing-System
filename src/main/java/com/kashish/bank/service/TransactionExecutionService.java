
package com.kashish.bank.service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kashish.bank.exception.AccountNotFoundException;
import com.kashish.bank.exception.BankingException;
import com.kashish.bank.exception.DuplicateTransactionException;
import com.kashish.bank.exception.InsufficientBalanceException;
import com.kashish.bank.exception.InvalidTransactionException;
import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionResult;
import com.kashish.bank.model.TransactionStatus;
import com.kashish.bank.model.TransactionType;

@Service
public class TransactionExecutionService {

    private final DataSource dataSource;

    public TransactionExecutionService(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Transactional(rollbackFor = Exception.class)
    public TransactionResult execute(TransactionRequest request)
            throws BankingException {

        long started = System.nanoTime();

        Connection connection =
                DataSourceUtils.getConnection(dataSource);

        try {

            // Step 1: Identify accounts and acquire locks in sorted order.
            List<String> accounts = involvedAccounts(request);

            Map<String, BigDecimal> balances =
                    lockAccounts(connection, accounts);

            // Step 2: Prevent duplicate transaction processing.
            if (alreadyProcessed(connection, request.transactionId())) {
                throw new DuplicateTransactionException(
                        request.transactionId());
            }

            // Step 3: Validate account and balance conditions.
            validateAccounts(request, balances);

            BigDecimal sourceBalance =
                    request.sourceAccount() == null
                            ? null
                            : balances.get(request.sourceAccount());

            BigDecimal destinationBalance =
                    request.destinationAccount() == null
                            ? null
                            : balances.get(request.destinationAccount());

            // Step 4: Execute transaction.
            switch (request.type()) {

                case DEPOSIT -> destinationBalance = credit(
                        connection,
                        request.destinationAccount(),
                        request.amount(),
                        destinationBalance);

                case WITHDRAWAL -> sourceBalance = debit(
                        connection,
                        request.sourceAccount(),
                        request.amount(),
                        sourceBalance);

                case TRANSFER -> {

                    sourceBalance = debit(
                            connection,
                            request.sourceAccount(),
                            request.amount(),
                            sourceBalance);

                    destinationBalance = credit(
                            connection,
                            request.destinationAccount(),
                            request.amount(),
                            destinationBalance);
                }
            }

            // Step 5: Save successful transaction.
            insertTransaction(
                    connection,
                    request,
                    TransactionStatus.SUCCESS,
                    null);

            // Step 6: Save audit record.
            insertAudit(
                    connection,
                    request,
                    TransactionStatus.SUCCESS,
                    "Processed successfully");

            // Step 7: Return transaction result.
            long duration = elapsed(started);

            return new TransactionResult(
                    request.transactionId(),
                    TransactionStatus.SUCCESS,
                    "Processed successfully",
                    sourceBalance,
                    destinationBalance,
                    duration);

        } catch (BankingException exception) {

            // Spring rolls back the transaction because of rollbackFor.
            throw exception;

        } catch (SQLException exception) {

            if (isDuplicateKey(exception)) {
                throw new DuplicateTransactionException(
                        request.transactionId());
            }

            throw new BankingException(
                    "Transaction could not be completed",
                    exception);

        } finally {

            // Keep Spring's transaction-bound connection management.
            DataSourceUtils.releaseConnection(
                    connection,
                    dataSource);
        }
    }

    // --------------------------------------------------
    // DUPLICATE TRANSACTION CHECK
    // --------------------------------------------------

    private boolean alreadyProcessed(
            Connection connection,
            String transactionId)
            throws SQLException {

        String sql = """
                SELECT 1
                FROM transactions
                WHERE transaction_id = ?

                UNION ALL

                SELECT 1
                FROM failed_transaction
                WHERE transaction_id = ?

                LIMIT 1
                """;

        try (PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setString(1, transactionId);
            ps.setString(2, transactionId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // --------------------------------------------------
    // ACCOUNT LOCKING
    // --------------------------------------------------

    private List<String> involvedAccounts(
            TransactionRequest request) {

        List<String> accounts = new ArrayList<>();

        if (request.sourceAccount() != null) {
            accounts.add(request.sourceAccount());
        }

        if (request.destinationAccount() != null) {
            accounts.add(request.destinationAccount());
        }

        Collections.sort(accounts);

        return accounts;
    }

    private Map<String, BigDecimal> lockAccounts(
            Connection connection,
            List<String> accountIds)
            throws SQLException, BankingException {

        Map<String, BigDecimal> balances = new HashMap<>();

        String sql = """
                SELECT balance, status
                FROM account
                WHERE account_no = ?
                FOR UPDATE
                """;

        for (String accountId : accountIds) {

            try (PreparedStatement ps =
                         connection.prepareStatement(sql)) {

                ps.setString(1, accountId);

                try (ResultSet rs = ps.executeQuery()) {

                    if (!rs.next()) {
                        throw new AccountNotFoundException(accountId);
                    }

                    String status = rs.getString("status");

                    if (!"ACTIVE".equals(status)) {
                        throw new InvalidTransactionException(
                                "Account is not active: " + accountId);
                    }

                    balances.put(
                            accountId,
                            rs.getBigDecimal("balance"));
                }
            }
        }

        return balances;
    }

    // --------------------------------------------------
    // ACCOUNT VALIDATION
    // --------------------------------------------------

    private void validateAccounts(
            TransactionRequest request,
            Map<String, BigDecimal> balances)
            throws AccountNotFoundException,
                   InsufficientBalanceException {

        if (request.sourceAccount() != null
                && !balances.containsKey(request.sourceAccount())) {

            throw new AccountNotFoundException(
                    request.sourceAccount());
        }

        if (request.destinationAccount() != null
                && !balances.containsKey(request.destinationAccount())) {

            throw new AccountNotFoundException(
                    request.destinationAccount());
        }

        if (request.sourceAccount() != null
                && request.type() != TransactionType.DEPOSIT
                && balances.get(request.sourceAccount())
                        .compareTo(request.amount()) < 0) {

            throw new InsufficientBalanceException(
                    request.sourceAccount());
        }
    }

    // --------------------------------------------------
    // DEBIT
    // --------------------------------------------------

    private BigDecimal debit(
            Connection connection,
            String accountId,
            BigDecimal amount,
            BigDecimal oldBalance)
            throws SQLException, InsufficientBalanceException {

        String sql = """
                UPDATE account
                SET balance = balance - ?
                WHERE account_no = ?
                  AND status = 'ACTIVE'
                  AND balance >= ?
                """;

        try (PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setBigDecimal(1, amount);
            ps.setString(2, accountId);
            ps.setBigDecimal(3, amount);

            if (ps.executeUpdate() != 1) {
                throw new InsufficientBalanceException(accountId);
            }
        }

        return oldBalance.subtract(amount);
    }

    // --------------------------------------------------
    // CREDIT
    // --------------------------------------------------

    private BigDecimal credit(
            Connection connection,
            String accountId,
            BigDecimal amount,
            BigDecimal oldBalance)
            throws SQLException {

        String sql = """
                UPDATE account
                SET balance = balance + ?
                WHERE account_no = ?
                  AND status = 'ACTIVE'
                """;

        try (PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setBigDecimal(1, amount);
            ps.setString(2, accountId);

            if (ps.executeUpdate() != 1) {
                throw new SQLException(
                        "Destination account is not active: "
                                + accountId);
            }
        }

        return oldBalance.add(amount);
    }

    // --------------------------------------------------
    // TRANSACTION INSERTION
    // --------------------------------------------------

    private void insertTransaction(
            Connection connection,
            TransactionRequest request,
            TransactionStatus status,
            String reason)
            throws SQLException {

        String sql = """
                INSERT INTO transactions
                (
                    transaction_id,
                    source_account,
                    destination_account,
                    amount,
                    transaction_type,
                    status,
                    failure_reason
                )
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;

        try (PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setString(1, request.transactionId());
            ps.setString(2, request.sourceAccount());
            ps.setString(3, request.destinationAccount());
            ps.setBigDecimal(4, request.amount());
            ps.setString(5, request.type().name());
            ps.setString(6, status.name());
            ps.setString(7, reason);

            ps.executeUpdate();
        }
    }

    // --------------------------------------------------
    // AUDIT INSERTION
    // --------------------------------------------------

    private void insertAudit(
            Connection connection,
            TransactionRequest request,
            TransactionStatus status,
            String reason)
            throws SQLException {

        String sql = """
                INSERT INTO transaction_audit
                (
                    transaction_id,
                    transaction_type,
                    status,
                    reason,
                    thread_name
                )
                VALUES (?, ?, ?, ?, ?)
                """;

        try (PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setString(1, request.transactionId());
            ps.setString(2, request.type().name());
            ps.setString(3, status.name());
            ps.setString(4, reason);
            ps.setString(
                    5,
                    Thread.currentThread().getName());

            ps.executeUpdate();
        }
    }

    // --------------------------------------------------
    // DUPLICATE KEY DETECTION
    // --------------------------------------------------

    private boolean isDuplicateKey(SQLException exception) {

        SQLException current = exception;

        while (current != null) {

            if (current.getErrorCode() == 1062) {
                return true;
            }

            current = current.getNextException();
        }

        return false;
    }

    // --------------------------------------------------
    // EXECUTION TIME
    // --------------------------------------------------

    private long elapsed(long started) {
        return (System.nanoTime() - started) / 1_000_000;
    }
}
