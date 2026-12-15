
package com.kashish.bank.service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.kashish.bank.config.Database;

@Service
public class ReportsService {

    private static final String TRANSACTION_CTE = """
        WITH all_transactions AS (
            SELECT
                transaction_id AS transactionId,
                source_account AS sourceAccount,
                destination_account AS destinationAccount,
                transaction_type AS transactionType,
                amount,
                status,
                CAST(NULL AS CHAR(255)) AS failureReason,
                created_at AS createdAt
            FROM transactions
            WHERE (source_account IS NULL OR source_account NOT LIKE 'BENCH-%')
              AND (destination_account IS NULL OR destination_account NOT LIKE 'BENCH-%')

            UNION ALL

            SELECT
                transaction_id AS transactionId,
                source_account AS sourceAccount,
                destination_account AS destinationAccount,
                transaction_type AS transactionType,
                amount,
                status,
                failure_reason AS failureReason,
                created_at AS createdAt
            FROM failed_transaction
            WHERE (source_account IS NULL OR source_account NOT LIKE 'BENCH-%')
              AND (destination_account IS NULL OR destination_account NOT LIKE 'BENCH-%')
        )
        """;

    // =========================================================
    // SUMMARY
    // =========================================================

    public Map<String, Object> getSummary(
            LocalDate from, LocalDate to, Long customerId) {

        StringBuilder sql = new StringBuilder(TRANSACTION_CTE);

        sql.append("""
            SELECT
                COUNT(*) AS totalTransactions,
                COALESCE(SUM(amount), 0) AS totalAmount,
                COALESCE(SUM(CASE WHEN status = 'SUCCESS' THEN 1 ELSE 0 END), 0) AS successfulTransactions,
                COALESCE(SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END), 0) AS failedTransactions,
                COALESCE(SUM(CASE WHEN status = 'REJECTED' THEN 1 ELSE 0 END), 0) AS rejectedTransactions,
                COALESCE(SUM(CASE WHEN status = 'SUCCESS' THEN amount ELSE 0 END), 0) AS successfulAmount,
                COALESCE(SUM(CASE WHEN transactionType = 'DEPOSIT' AND status = 'SUCCESS' THEN amount ELSE 0 END), 0) AS depositAmount,
                COALESCE(SUM(CASE WHEN transactionType = 'WITHDRAWAL' AND status = 'SUCCESS' THEN amount ELSE 0 END), 0) AS withdrawalAmount,
                COALESCE(SUM(CASE WHEN transactionType = 'TRANSFER' AND status = 'SUCCESS' THEN amount ELSE 0 END), 0) AS transferAmount,
                COALESCE(AVG(amount), 0) AS averageTransactionAmount,
                COALESCE(100.0 * SUM(CASE WHEN status = 'SUCCESS' THEN 1 ELSE 0 END) / NULLIF(COUNT(*), 0), 0) AS successRate
            FROM all_transactions t
            WHERE 1 = 1
            """);

        List<Object> parameters = new ArrayList<>();
        appendDateFilters(sql, parameters, from, to);
        appendCustomerFilter(sql, parameters, customerId);

        Map<String, Object> summary =
                executeSingleRow(sql.toString(), parameters);

        summary.put(
                "netCashFlow",
                toDouble(summary.get("depositAmount"))
                        - toDouble(summary.get("withdrawalAmount")));

        return summary;
    }

    // =========================================================
    // TRANSACTION TRENDS
    // =========================================================

    public List<Map<String, Object>> getTrends(
            LocalDate from, LocalDate to,
            String groupBy, Long customerId) {

        String dateExpression;

        switch (groupBy == null ? "DAY" : groupBy.toUpperCase()) {
            case "WEEK" ->
                dateExpression = "DATE_FORMAT(createdAt, '%x-W%v')";
            case "MONTH" ->
                dateExpression = "DATE_FORMAT(createdAt, '%Y-%m')";
            default ->
                dateExpression = "DATE_FORMAT(createdAt, '%Y-%m-%d')";
        }

        StringBuilder sql = new StringBuilder(TRANSACTION_CTE);

        sql.append("""
            SELECT
            """).append(dateExpression).append("""
                AS period,
                COUNT(*) AS transactionCount,
                COALESCE(SUM(amount), 0) AS totalAmount,
                SUM(CASE WHEN status = 'SUCCESS' THEN 1 ELSE 0 END) AS successfulTransactions,
                SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) AS failedTransactions,
                SUM(CASE WHEN status = 'REJECTED' THEN 1 ELSE 0 END) AS rejectedTransactions
            FROM all_transactions t
            WHERE 1 = 1
            """);

        List<Object> parameters = new ArrayList<>();
        appendDateFilters(sql, parameters, from, to);
        appendCustomerFilter(sql, parameters, customerId);

        sql.append(" GROUP BY period ORDER BY period ");

        return executeList(sql.toString(), parameters);
    }

    // =========================================================
    // TRANSACTION DISTRIBUTION
    // =========================================================

    public List<Map<String, Object>> getDistribution(
            LocalDate from, LocalDate to, Long customerId) {

        StringBuilder sql = new StringBuilder(TRANSACTION_CTE);

        sql.append("""
            SELECT
                transactionType,
                COUNT(*) AS transactionCount,
                COALESCE(SUM(amount), 0) AS totalAmount,
                SUM(CASE WHEN status = 'SUCCESS' THEN 1 ELSE 0 END) AS successfulTransactions,
                SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) AS failedTransactions,
                SUM(CASE WHEN status = 'REJECTED' THEN 1 ELSE 0 END) AS rejectedTransactions
            FROM all_transactions t
            WHERE 1 = 1
            """);

        List<Object> parameters = new ArrayList<>();
        appendDateFilters(sql, parameters, from, to);
        appendCustomerFilter(sql, parameters, customerId);

        sql.append(" GROUP BY transactionType ORDER BY transactionType ");

        return executeList(sql.toString(), parameters);
    }

    // =========================================================
    // REPORT 1: TOP 10 ACCOUNTS BY TRANSACTION VOLUME
    // =========================================================

    public List<Map<String, Object>> getTopAccounts(
            LocalDate from, LocalDate to, Long customerId) {

        StringBuilder sql = new StringBuilder(TRANSACTION_CTE);

        sql.append("""
            , account_activity AS (
                SELECT sourceAccount AS accountNo, transactionId
                FROM all_transactions
                WHERE sourceAccount IS NOT NULL

                UNION ALL

                SELECT destinationAccount AS accountNo, transactionId
                FROM all_transactions
                WHERE destinationAccount IS NOT NULL
            )
            SELECT
                aa.accountNo,
                COUNT(*) AS transactionCount
            FROM account_activity aa
            JOIN account a ON a.account_no = aa.accountNo
            WHERE a.account_no NOT LIKE 'BENCH-%'
            """);

        List<Object> parameters = new ArrayList<>();

        if (from != null) {
            sql.append("""
                AND EXISTS (
                    SELECT 1 FROM all_transactions t
                    WHERE t.transactionId = aa.transactionId
                      AND t.createdAt >= ?
                )
                """);
            parameters.add(java.sql.Date.valueOf(from));
        }

        if (to != null) {
            sql.append("""
                AND EXISTS (
                    SELECT 1 FROM all_transactions t
                    WHERE t.transactionId = aa.transactionId
                      AND t.createdAt < DATE_ADD(?, INTERVAL 1 DAY)
                )
                """);
            parameters.add(java.sql.Date.valueOf(to));
        }

        if (customerId != null) {
            sql.append(" AND a.customer_id = ? ");
            parameters.add(customerId);
        }

        sql.append("""
            GROUP BY aa.accountNo
            ORDER BY transactionCount DESC, aa.accountNo
            LIMIT 10
            """);

        return executeList(sql.toString(), parameters);
    }

    // =========================================================
    // REPORT 2: FAILED TRANSACTIONS BY REASON
    // =========================================================

    public List<Map<String, Object>> getFailedByReason(
            LocalDate from, LocalDate to, Long customerId) {

        StringBuilder sql = new StringBuilder(TRANSACTION_CTE);

        sql.append("""
            SELECT
                COALESCE(NULLIF(failureReason, ''), 'Unspecified') AS failureReason,
                COUNT(*) AS failureCount,
                COALESCE(SUM(amount), 0) AS totalAmount
            FROM all_transactions t
            WHERE status IN ('FAILED', 'REJECTED')
            """);

        List<Object> parameters = new ArrayList<>();
        appendDateFilters(sql, parameters, from, to);
        appendCustomerFilter(sql, parameters, customerId);

        sql.append("""
            GROUP BY COALESCE(NULLIF(failureReason, ''), 'Unspecified')
            ORDER BY failureCount DESC
            """);

        return executeList(sql.toString(), parameters);
    }

    // =========================================================
    // REPORT 3: DAILY TRANSACTION AMOUNT BY TYPE
    // =========================================================

    public List<Map<String, Object>> getDailyAmountByType(
            LocalDate from, LocalDate to, Long customerId) {

        StringBuilder sql = new StringBuilder(TRANSACTION_CTE);

        sql.append("""
            SELECT
                DATE(createdAt) AS transactionDate,
                transactionType,
                COUNT(*) AS transactionCount,
                COALESCE(SUM(amount), 0) AS totalAmount
            FROM all_transactions t
            WHERE 1 = 1
            """);

        List<Object> parameters = new ArrayList<>();
        appendDateFilters(sql, parameters, from, to);
        appendCustomerFilter(sql, parameters, customerId);

        sql.append("""
            GROUP BY DATE(createdAt), transactionType
            ORDER BY transactionDate, transactionType
            """);

        return executeList(sql.toString(), parameters);
    }

    // =========================================================
    // REPORT 4: ACCOUNTS WITH MORE THAN N TRANSACTIONS
    // =========================================================

    public List<Map<String, Object>> getAccountsAboveThreshold(
            LocalDate from, LocalDate to,
            int threshold, Long customerId) {

        if (threshold < 0 || threshold > 1_000_000) {
            throw new IllegalArgumentException(
                    "Threshold must be between 0 and 1000000");
        }

        StringBuilder sql = new StringBuilder(TRANSACTION_CTE);

        sql.append("""
            , account_activity AS (
                SELECT sourceAccount AS accountNo, transactionId, createdAt
                FROM all_transactions
                WHERE sourceAccount IS NOT NULL

                UNION ALL

                SELECT destinationAccount AS accountNo, transactionId, createdAt
                FROM all_transactions
                WHERE destinationAccount IS NOT NULL
            )
            SELECT
                aa.accountNo,
                COUNT(*) AS transactionCount
            FROM account_activity aa
            JOIN account a ON a.account_no = aa.accountNo
            WHERE a.account_no NOT LIKE 'BENCH-%'
            """);

        List<Object> parameters = new ArrayList<>();

        if (from != null) {
            sql.append(" AND aa.createdAt >= ? ");
            parameters.add(java.sql.Date.valueOf(from));
        }

        if (to != null) {
            sql.append(" AND aa.createdAt < DATE_ADD(?, INTERVAL 1 DAY) ");
            parameters.add(java.sql.Date.valueOf(to));
        }

        if (customerId != null) {
            sql.append(" AND a.customer_id = ? ");
            parameters.add(customerId);
        }

        sql.append("""
            GROUP BY aa.accountNo
            HAVING COUNT(*) > ?
            ORDER BY transactionCount DESC
            """);

        parameters.add(threshold);

        return executeList(sql.toString(), parameters);
    }

    // =========================================================
    // PAGINATED TRANSACTION HISTORY
    // =========================================================

    public Map<String, Object> getTransactions(
            LocalDate from, LocalDate to,
            String type, String status,
            int page, int size, Long customerId) {

        if (page < 0) {
            throw new IllegalArgumentException(
                    "Page number cannot be negative");
        }

        if (size < 1 || size > 200) {
            throw new IllegalArgumentException(
                    "Page size must be between 1 and 200");
        }

        StringBuilder where = new StringBuilder(" WHERE 1 = 1 ");
        List<Object> parameters = new ArrayList<>();

        appendDateFilters(where, parameters, from, to);

        if (type != null && !type.isBlank()) {
            where.append(" AND transactionType = ? ");
            parameters.add(type.toUpperCase());
        }

        if (status != null && !status.isBlank()) {
            where.append(" AND status = ? ");
            parameters.add(status.toUpperCase());
        }

        if (customerId != null) {
            where.append("""
                AND EXISTS (
                    SELECT 1 FROM account a
                    WHERE a.customer_id = ?
                      AND a.account_no NOT LIKE 'BENCH-%'
                      AND (
                          a.account_no = t.sourceAccount
                          OR a.account_no = t.destinationAccount
                      )
                )
                """);
            parameters.add(customerId);
        }

        String countSql = TRANSACTION_CTE + """
            SELECT COUNT(*) AS totalElements
            FROM all_transactions t
            """ + where;

        long totalElements = 0;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(countSql)) {

            bindParameters(statement, parameters);

            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    totalElements = result.getLong("totalElements");
                }
            }

        } catch (SQLException exception) {
            throw new RuntimeException(
                    "Unable to count report transactions", exception);
        }

        String dataSql = TRANSACTION_CTE + """
            SELECT
                transactionId, sourceAccount, destinationAccount,
                transactionType, amount, status, failureReason, createdAt
            FROM all_transactions t
            """ + where + """
            ORDER BY createdAt DESC, transactionId
            LIMIT ? OFFSET ?
            """;

        List<Object> dataParameters = new ArrayList<>(parameters);
        dataParameters.add(size);
        dataParameters.add((long) page * size);

        List<Map<String, Object>> records =
                executeList(dataSql, dataParameters);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("content", records);
        response.put("page", page);
        response.put("size", size);
        response.put("totalElements", totalElements);
        response.put(
                "totalPages",
                (int) Math.ceil((double) totalElements / size));

        return response;
    }

    // =========================================================
    // DATE FILTERS
    // =========================================================

    private void appendDateFilters(
            StringBuilder sql, List<Object> parameters,
            LocalDate from, LocalDate to) {

        if (from != null) {
            sql.append(" AND createdAt >= ? ");
            parameters.add(java.sql.Date.valueOf(from));
        }

        if (to != null) {
            sql.append(" AND createdAt < DATE_ADD(?, INTERVAL 1 DAY) ");
            parameters.add(java.sql.Date.valueOf(to));
        }
    }

    // =========================================================
    // CUSTOMER ACCESS FILTER
    // =========================================================

    private void appendCustomerFilter(
            StringBuilder sql, List<Object> parameters,
            Long customerId) {

        if (customerId != null) {
            sql.append("""
                AND EXISTS (
                    SELECT 1 FROM account a
                    WHERE a.customer_id = ?
                      AND a.account_no NOT LIKE 'BENCH-%'
                      AND (
                          a.account_no = t.sourceAccount
                          OR a.account_no = t.destinationAccount
                      )
                )
                """);
            parameters.add(customerId);
        }
    }

    // =========================================================
    // EXECUTE SINGLE ROW
    // =========================================================

    private Map<String, Object> executeSingleRow(
            String sql, List<Object> parameters) {

        Map<String, Object> resultMap = new LinkedHashMap<>();

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            bindParameters(statement, parameters);

            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    var metadata = result.getMetaData();

                    for (int i = 1;
                         i <= metadata.getColumnCount(); i++) {
                        resultMap.put(
                                metadata.getColumnLabel(i),
                                result.getObject(i));
                    }
                }
            }

        } catch (SQLException exception) {
            throw new RuntimeException(
                    "Unable to generate report summary", exception);
        }

        return resultMap;
    }

    // =========================================================
    // EXECUTE LIST
    // =========================================================

    private List<Map<String, Object>> executeList(
            String sql, List<Object> parameters) {

        List<Map<String, Object>> data = new ArrayList<>();

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            bindParameters(statement, parameters);

            try (ResultSet result = statement.executeQuery()) {
                var metadata = result.getMetaData();

                while (result.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();

                    for (int i = 1;
                         i <= metadata.getColumnCount(); i++) {
                        row.put(
                                metadata.getColumnLabel(i),
                                result.getObject(i));
                    }

                    data.add(row);
                }
            }

        } catch (SQLException exception) {
            throw new RuntimeException(
                    "Unable to generate report data", exception);
        }

        return data;
    }

    // =========================================================
    // BIND PARAMETERS
    // =========================================================

    private void bindParameters(
            PreparedStatement statement,
            List<Object> parameters) throws SQLException {

        for (int i = 0; i < parameters.size(); i++) {
            statement.setObject(i + 1, parameters.get(i));
        }
    }

    // =========================================================
    // NUMBER CONVERSION
    // =========================================================

    private double toDouble(Object value) {
        return value instanceof Number number
                ? number.doubleValue()
                : 0.0;
    }
}
