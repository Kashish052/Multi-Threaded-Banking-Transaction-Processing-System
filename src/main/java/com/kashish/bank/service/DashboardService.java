
package com.kashish.bank.service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.juli.logging.LogFactory;
import org.springframework.stereotype.Service;

import com.kashish.bank.config.Database;

@Service
public class DashboardService {

    private static final String TRANSACTION_FILTER = """
        COALESCE(source_account, '') NOT LIKE 'BENCH-%'
        AND COALESCE(destination_account, '') NOT LIKE 'BENCH-%'
        """;

    // =========================================================
    // ADMIN DASHBOARD STATISTICS
    // =========================================================

    public Map<String, Object> getDashboardStats() {

        Map<String, Object> stats = new LinkedHashMap<>();

        String sql = """
            WITH transaction_stats AS (

                SELECT
                    COUNT(*) AS totalTransactions,
                    SUM(CASE WHEN status = 'SUCCESS'
                        THEN 1 ELSE 0 END) AS successfulTransactions,
                    0 AS failedTransactions
                FROM transactions
                WHERE COALESCE(source_account, '') NOT LIKE 'BENCH-%'
                  AND COALESCE(destination_account, '') NOT LIKE 'BENCH-%'

                UNION ALL

                SELECT
                    COUNT(*) AS totalTransactions,
                    0 AS successfulTransactions,
                    SUM(CASE WHEN status = 'FAILED'
                        THEN 1 ELSE 0 END) AS failedTransactions
                FROM failed_transaction
                WHERE COALESCE(source_account, '') NOT LIKE 'BENCH-%'
                  AND COALESCE(destination_account, '') NOT LIKE 'BENCH-%'
            ),

            account_stats AS (
                SELECT
                    COUNT(*) AS totalAccounts,
                    COALESCE(SUM(balance), 0) AS totalBalance,
                    COALESCE(SUM(
                        CASE WHEN status = 'ACTIVE'
                        THEN 1 ELSE 0 END
                    ), 0) AS activeAccounts,
                    COALESCE(SUM(
                        CASE WHEN status <> 'ACTIVE'
                        THEN 1 ELSE 0 END
                    ), 0) AS inactiveAccounts
                FROM account
                WHERE COALESCE(account_no, '') NOT LIKE 'BENCH-%'
            )

            SELECT
                (SELECT COUNT(*) FROM customer) AS totalCustomers,

                a.totalAccounts,
                a.totalBalance,
                a.activeAccounts,
                a.inactiveAccounts,

                COALESCE(SUM(t.totalTransactions), 0)
                    AS totalTransactions,

                COALESCE(SUM(t.successfulTransactions), 0)
                    AS successfulTransactions,

                COALESCE(SUM(t.failedTransactions), 0)
                    AS failedTransactions

            FROM account_stats a
            CROSS JOIN transaction_stats t
            GROUP BY
                a.totalAccounts,
                a.totalBalance,
                a.activeAccounts,
                a.inactiveAccounts
            """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            if (result.next()) {

                stats.put("totalCustomers",
                        result.getLong("totalCustomers"));

                stats.put("totalAccounts",
                        result.getLong("totalAccounts"));

                stats.put("totalTransactions",
                        result.getLong("totalTransactions"));

                stats.put("totalBalance",
                        result.getBigDecimal("totalBalance"));

                stats.put("successfulTransactions",
                        result.getLong("successfulTransactions"));

                stats.put("failedTransactions",
                        result.getLong("failedTransactions"));

                stats.put("activeAccounts",
                        result.getLong("activeAccounts"));

                stats.put("inactiveAccounts",
                        result.getLong("inactiveAccounts"));
            }

        } catch (SQLException exception) {

            throw new RuntimeException(
                    "Unable to fetch dashboard statistics",
                    exception
            );
        }

        return stats;
    }

    // =========================================================
    // ADMIN TRANSACTION VOLUME - OPTIMIZED DATE FILTERING
    // =========================================================

    public List<Map<String, Object>> getTransactionVolume() {

        List<Map<String, Object>> data = new ArrayList<>();

        String sql = """
            SELECT
                DATE(all_transactions.created_at) AS transactionDate,
                COUNT(*) AS transactionCount
            FROM (
                SELECT created_at, source_account, destination_account
                FROM transactions
                WHERE created_at >= CURRENT_DATE - INTERVAL 6 DAY
                  AND created_at < CURRENT_DATE + INTERVAL 1 DAY

                UNION ALL

                SELECT created_at, source_account, destination_account
                FROM failed_transaction
                WHERE created_at >= CURRENT_DATE - INTERVAL 6 DAY
                  AND created_at < CURRENT_DATE + INTERVAL 1 DAY
            ) AS all_transactions
            WHERE COALESCE(source_account, '') NOT LIKE 'BENCH-%'
              AND COALESCE(destination_account, '') NOT LIKE 'BENCH-%'
            GROUP BY DATE(all_transactions.created_at)
            ORDER BY transactionDate
            """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {

                Map<String, Object> item = new LinkedHashMap<>();

                item.put("day",
                        result.getDate("transactionDate")
                                .toLocalDate().toString());

                item.put("transactions",
                        result.getLong("transactionCount"));

                data.add(item);
            }

        } catch (SQLException exception) {

            throw new RuntimeException(
                    "Unable to fetch transaction volume",
                    exception
            );
        }

        return data;
    }

    // =========================================================
    // ADMIN TRANSACTION DISTRIBUTION
    // =========================================================

    public List<Map<String, Object>> getTransactionDistribution() {

        List<Map<String, Object>> data = new ArrayList<>();

        String sql = """
            SELECT
                transaction_type,
                COUNT(*) AS transactionCount
            FROM (
                SELECT transaction_type, source_account, destination_account
                FROM transactions

                UNION ALL

                SELECT transaction_type, source_account, destination_account
                FROM failed_transaction
            ) AS all_transactions
            WHERE COALESCE(source_account, '') NOT LIKE 'BENCH-%'
              AND COALESCE(destination_account, '') NOT LIKE 'BENCH-%'
            GROUP BY transaction_type
            ORDER BY transaction_type
            """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {

                Map<String, Object> item = new LinkedHashMap<>();

                String type = result.getString("transaction_type");

                item.put("name", formatTransactionType(type));
                item.put("value",
                        result.getLong("transactionCount"));

                data.add(item);
            }

        } catch (SQLException exception) {

            throw new RuntimeException(
                    "Unable to fetch transaction distribution",
                    exception
            );
        }

        return data;
    }

    // =========================================================
    // ADMIN RECENT TRANSACTIONS
    // =========================================================

    public List<Map<String, Object>> getRecentTransactions() {

        String sql = """
            SELECT
                transaction_id AS transactionId,
                source_account AS sourceAccount,
                destination_account AS destinationAccount,
                transaction_type AS transactionType,
                amount,
                status,
                created_at AS createdAt
            FROM transactions
            WHERE COALESCE(source_account, '') NOT LIKE 'BENCH-%'
              AND COALESCE(destination_account, '') NOT LIKE 'BENCH-%'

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
            WHERE COALESCE(source_account, '') NOT LIKE 'BENCH-%'
              AND COALESCE(destination_account, '') NOT LIKE 'BENCH-%'

            ORDER BY createdAt DESC
            LIMIT 10
            """;

        return fetchRecentTransactions(sql, null);
    }

    // =========================================================
    // CUSTOMER DASHBOARD STATISTICS
    // =========================================================

    public Map<String, Object> getCustomerDashboardStats(
            Long customerId) {
                LogFactory.getLog(DashboardService.class).info("Fetching customer dashboard statistics for customerId: " + customerId);
                long startTime = System.currentTimeMillis();
        Map<String, Object> stats = new LinkedHashMap<>();

        String sql = """
            SELECT
                (SELECT COUNT(*)
                 FROM account
                 WHERE customer_id = ?
                   AND account_no NOT LIKE 'BENCH-%')
                    AS totalAccounts,

                (SELECT COALESCE(SUM(balance), 0)
                 FROM account
                 WHERE customer_id = ?
                   AND account_no NOT LIKE 'BENCH-%')
                    AS totalBalance,

                (SELECT COUNT(*)
                 FROM account
                 WHERE customer_id = ?
                   AND status = 'ACTIVE'
                   AND account_no NOT LIKE 'BENCH-%')
                    AS activeAccounts,

                (SELECT COUNT(*)
                 FROM account
                 WHERE customer_id = ?
                   AND status <> 'ACTIVE'
                   AND account_no NOT LIKE 'BENCH-%')
                    AS inactiveAccounts,

                (
                    SELECT COUNT(*)
                    FROM (
                        SELECT source_account, destination_account
                        FROM transactions

                        UNION ALL

                        SELECT source_account, destination_account
                        FROM failed_transaction
                    ) all_tx
                    WHERE EXISTS (
                        SELECT 1
                        FROM account a
                        WHERE a.customer_id = ?
                          AND (
                              a.account_no = all_tx.source_account
                              OR a.account_no = all_tx.destination_account
                          )
                    )
                    AND COALESCE(all_tx.source_account, '') NOT LIKE 'BENCH-%'
                    AND COALESCE(all_tx.destination_account, '') NOT LIKE 'BENCH-%'
                ) AS totalTransactions,

                (SELECT COUNT(*)
                 FROM transactions t
                 WHERE t.status = 'SUCCESS'
                   AND EXISTS (
                       SELECT 1 FROM account a
                       WHERE a.customer_id = ?
                         AND (a.account_no = t.source_account
                           OR a.account_no = t.destination_account)
                   )
                   AND COALESCE(t.source_account, '') NOT LIKE 'BENCH-%'
                   AND COALESCE(t.destination_account, '') NOT LIKE 'BENCH-%')
                    AS successfulTransactions,

                (SELECT COUNT(*)
                 FROM failed_transaction f
                 WHERE f.status = 'FAILED'
                   AND EXISTS (
                       SELECT 1 FROM account a
                       WHERE a.customer_id = ?
                         AND (a.account_no = f.source_account
                           OR a.account_no = f.destination_account)
                   )
                   AND COALESCE(f.source_account, '') NOT LIKE 'BENCH-%'
                   AND COALESCE(f.destination_account, '') NOT LIKE 'BENCH-%')
                    AS failedTransactions
            """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            for (int i = 1; i <= 7; i++) {
                statement.setLong(i, customerId);
            }

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {

                    stats.put("totalAccounts",
                            result.getLong("totalAccounts"));

                    stats.put("totalBalance",
                            result.getBigDecimal("totalBalance"));

                    stats.put("activeAccounts",
                            result.getLong("activeAccounts"));

                    stats.put("inactiveAccounts",
                            result.getLong("inactiveAccounts"));

                    stats.put("totalTransactions",
                            result.getLong("totalTransactions"));

                    stats.put("successfulTransactions",
                            result.getLong("successfulTransactions"));

                    stats.put("failedTransactions",
                            result.getLong("failedTransactions"));
                }
            }
            long endTime = System.currentTimeMillis();
            LogFactory.getLog(DashboardService.class).info("Fetched customer dashboard statistics for customerId: " + customerId + " in " + (endTime - startTime) + " ms");

        } catch (SQLException exception) {

            throw new RuntimeException(
                    "Unable to fetch customer dashboard statistics",
                    exception
            );
        }

        return stats;
    }

    // =========================================================
    // CUSTOMER TRANSACTION VOLUME
    // =========================================================

    public List<Map<String, Object>> getCustomerTransactionVolume(
            Long customerId) {

        String sql = """
            SELECT
                DATE(t.created_at) AS transactionDate,
                COUNT(*) AS transactionCount
            FROM (
                SELECT created_at, source_account, destination_account
                FROM transactions
                WHERE created_at >= CURRENT_DATE - INTERVAL 6 DAY
                  AND created_at < CURRENT_DATE + INTERVAL 1 DAY

                UNION ALL

                SELECT created_at, source_account, destination_account
                FROM failed_transaction
                WHERE created_at >= CURRENT_DATE - INTERVAL 6 DAY
                  AND created_at < CURRENT_DATE + INTERVAL 1 DAY
            ) t
            WHERE COALESCE(t.source_account, '') NOT LIKE 'BENCH-%'
              AND COALESCE(t.destination_account, '') NOT LIKE 'BENCH-%'
              AND EXISTS (
                  SELECT 1 FROM account a
                  WHERE a.customer_id = ?
                    AND (a.account_no = t.source_account
                      OR a.account_no = t.destination_account)
              )
            GROUP BY DATE(t.created_at)
            ORDER BY transactionDate
            """;

        List<Map<String, Object>> data = new ArrayList<>();

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, customerId);

            try (ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    Map<String, Object> item = new LinkedHashMap<>();

                    item.put("day",
                            result.getDate("transactionDate")
                                    .toLocalDate().toString());

                    item.put("transactions",
                            result.getLong("transactionCount"));

                    data.add(item);
                }
            }

        } catch (SQLException exception) {

            throw new RuntimeException(
                    "Unable to fetch customer transaction volume",
                    exception
            );
        }

        return data;
    }

    // =========================================================
    // CUSTOMER TRANSACTION DISTRIBUTION
    // =========================================================

    public List<Map<String, Object>> getCustomerTransactionDistribution(
            Long customerId) {

        String sql = """
            SELECT
                t.transaction_type,
                COUNT(*) AS transactionCount
            FROM (
                SELECT transaction_type, source_account, destination_account
                FROM transactions

                UNION ALL

                SELECT transaction_type, source_account, destination_account
                FROM failed_transaction
            ) t
            WHERE COALESCE(t.source_account, '') NOT LIKE 'BENCH-%'
              AND COALESCE(t.destination_account, '') NOT LIKE 'BENCH-%'
              AND EXISTS (
                  SELECT 1 FROM account a
                  WHERE a.customer_id = ?
                    AND (a.account_no = t.source_account
                      OR a.account_no = t.destination_account)
              )
            GROUP BY t.transaction_type
            ORDER BY t.transaction_type
            """;

        List<Map<String, Object>> data = new ArrayList<>();

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, customerId);

            try (ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    Map<String, Object> item = new LinkedHashMap<>();

                    String type = result.getString("transaction_type");

                    item.put("name", formatTransactionType(type));
                    item.put("value",
                            result.getLong("transactionCount"));

                    data.add(item);
                }
            }

        } catch (SQLException exception) {

            throw new RuntimeException(
                    "Unable to fetch customer transaction distribution",
                    exception
            );
        }

        return data;
    }

    // =========================================================
    // CUSTOMER RECENT TRANSACTIONS
    // =========================================================

    public List<Map<String, Object>> getCustomerRecentTransactions(
            Long customerId) {

        String sql = """
            SELECT *
            FROM (
                SELECT
                    transaction_id AS transactionId,
                    source_account AS sourceAccount,
                    destination_account AS destinationAccount,
                    transaction_type AS transactionType,
                    amount,
                    status,
                    created_at AS createdAt
                FROM transactions
                WHERE COALESCE(source_account, '') NOT LIKE 'BENCH-%'
                  AND COALESCE(destination_account, '') NOT LIKE 'BENCH-%'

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
                WHERE COALESCE(source_account, '') NOT LIKE 'BENCH-%'
                  AND COALESCE(destination_account, '') NOT LIKE 'BENCH-%'
            ) t
            WHERE EXISTS (
                SELECT 1 FROM account a
                WHERE a.customer_id = ?
                  AND (a.account_no = t.sourceAccount
                    OR a.account_no = t.destinationAccount)
            )
            ORDER BY t.createdAt DESC
            LIMIT 10
            """;

        return fetchRecentTransactions(sql, customerId);
    }

    // =========================================================
    // SHARED HELPERS
    // =========================================================

    private List<Map<String, Object>> fetchRecentTransactions(
            String sql, Long customerId) {

        List<Map<String, Object>> data = new ArrayList<>();

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            if (customerId != null) {
                statement.setLong(1, customerId);
            }

            try (ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    Map<String, Object> item = new LinkedHashMap<>();

                    item.put("transactionId",
                            result.getString("transactionId"));

                    item.put("sourceAccount",
                            result.getString("sourceAccount"));

                    item.put("destinationAccount",
                            result.getString("destinationAccount"));

                    item.put("transactionType",
                            result.getString("transactionType"));

                    item.put("amount",
                            result.getBigDecimal("amount"));

                    item.put("status",
                            result.getString("status"));

                    item.put("createdAt",
                            result.getTimestamp("createdAt"));

                    data.add(item);
                }
            }

        } catch (SQLException exception) {

            throw new RuntimeException(
                    "Unable to fetch recent transactions",
                    exception
            );
        }

        return data;
    }

    // =========================================================
    // FORMAT TRANSACTION TYPE
    // =========================================================

    private String formatTransactionType(String type) {

        if (type == null) {
            return "Other";
        }

        return switch (type.toUpperCase()) {

            case "DEPOSIT" -> "Deposits";

            case "WITHDRAWAL" -> "Withdrawals";

            case "TRANSFER" -> "Transfers";

            default -> type;
        };
    }
}
