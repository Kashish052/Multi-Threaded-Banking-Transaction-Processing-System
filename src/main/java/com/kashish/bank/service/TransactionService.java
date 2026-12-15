
package com.kashish.bank.service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.kashish.bank.config.Database;

@Service
public class TransactionService {

    private static final int MAX_PAGE_SIZE = 100;

    private static final String TRANSACTION_FILTER = """
        (source_account IS NULL OR source_account NOT LIKE 'BENCH-%')
        AND
        (destination_account IS NULL OR destination_account NOT LIKE 'BENCH-%')
        """;

    private static final String ALL_TRANSACTIONS_CTE = """
        WITH all_transactions AS (
            SELECT
                transaction_id AS transactionId,
                source_account AS sourceAccount,
                destination_account AS destinationAccount,
                transaction_type AS transactionType,
                amount,
                status,
                created_at AS createdAt
            FROM transactions
            WHERE
            """ + TRANSACTION_FILTER + """

            UNION ALL

            SELECT
                transaction_id AS transactionId,
                source_account AS sourceAccount,
                destination_account AS destinationAccount,
                transaction_type AS transactionType,
                amount,
                status,
                created_at AS createdAt
            FROM failed_transaction
            WHERE
            """ + TRANSACTION_FILTER + """
        )
        """;

    // =====================================================
    // ADMIN TRANSACTION HISTORY
    // =====================================================

    public Map<String, Object> getAllTransactions(
            int page, int size) {

        page = Math.max(page, 0);
        size = Math.max(1, Math.min(size, MAX_PAGE_SIZE));

        String countSql = ALL_TRANSACTIONS_CTE + """
            SELECT COUNT(*)
            FROM all_transactions
            """;

        String dataSql = ALL_TRANSACTIONS_CTE + """
            SELECT *
            FROM all_transactions
            ORDER BY createdAt DESC, transactionId DESC
            LIMIT ? OFFSET ?
            """;

        return buildPage(
                dataSql, countSql, null, page, size);
    }

    // =====================================================
    // CUSTOMER TRANSACTION HISTORY
    // =====================================================

    public Map<String, Object> getTransactionsByCustomerId(
            Long customerId, int page, int size) {

        page = Math.max(page, 0);
        size = Math.max(1, Math.min(size, MAX_PAGE_SIZE));

        String countSql = ALL_TRANSACTIONS_CTE + """
            SELECT COUNT(*)
            FROM all_transactions t
            WHERE EXISTS (
                SELECT 1
                FROM account a
                WHERE a.customer_id = ?
                  AND (
                      a.account_no = t.sourceAccount
                      OR a.account_no = t.destinationAccount
                  )
            )
            """;

        String dataSql = ALL_TRANSACTIONS_CTE + """
            SELECT t.*
            FROM all_transactions t
            WHERE EXISTS (
                SELECT 1
                FROM account a
                WHERE a.customer_id = ?
                  AND (
                      a.account_no = t.sourceAccount
                      OR a.account_no = t.destinationAccount
                  )
            )
            ORDER BY t.createdAt DESC, t.transactionId DESC
            LIMIT ? OFFSET ?
            """;

        return buildPage(
                dataSql, countSql, customerId, page, size);
    }

    // =====================================================
    // BUILD PAGINATED RESPONSE
    // =====================================================

    private Map<String, Object> buildPage(
            String dataSql,
            String countSql,
            Long customerId,
            int page,
            int size) {

        try (Connection connection = Database.getConnection()) {

            long total = fetchCount(
                    connection, countSql, customerId);

            List<Map<String, Object>> transactions =
                    fetchTransactions(
                            connection,
                            dataSql,
                            customerId,
                            size,
                            (long) page * size);

            long totalPages = (long) Math.ceil(
                    (double) total / size);

            Map<String, Object> response =
                    new LinkedHashMap<>();

            response.put("transactions", transactions);
            response.put("currentPage", page);
            response.put("pageSize", size);
            response.put("totalTransactions", total);
            response.put("totalPages", totalPages);

            return response;

        } catch (Exception e) {
            throw new RuntimeException(
                    "Failed to fetch transaction history", e);
        }
    }

    // =====================================================
    // COUNT TRANSACTIONS
    // =====================================================

    private long fetchCount(
            Connection connection,
            String sql,
            Long customerId) throws Exception {

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            if (customerId != null) {
                statement.setLong(1, customerId);
            }

            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        }
    }

    // =====================================================
    // FETCH PAGINATED TRANSACTIONS
    // =====================================================

    private List<Map<String, Object>> fetchTransactions(
            Connection connection,
            String sql,
            Long customerId,
            int size,
            long offset) throws Exception {

        List<Map<String, Object>> transactions =
                new ArrayList<>();

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            int index = 1;

            if (customerId != null) {
                statement.setLong(index++, customerId);
            }

            statement.setInt(index++, size);
            statement.setLong(index, offset);

            try (ResultSet rs = statement.executeQuery()) {

                while (rs.next()) {

                    Map<String, Object> transaction =
                            new LinkedHashMap<>();

                    transaction.put(
                            "transactionId",
                            rs.getString("transactionId"));

                    transaction.put(
                            "sourceAccount",
                            rs.getString("sourceAccount"));

                    transaction.put(
                            "destinationAccount",
                            rs.getString("destinationAccount"));

                    transaction.put(
                            "transactionType",
                            rs.getString("transactionType"));

                    transaction.put(
                            "amount",
                            rs.getBigDecimal("amount"));

                    transaction.put(
                            "status",
                            rs.getString("status"));

                    transaction.put(
                            "createdAt",
                            rs.getTimestamp("createdAt"));

                    transactions.add(transaction);
                }
            }
        }

        return transactions;
    }
}
