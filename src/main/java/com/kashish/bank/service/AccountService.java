
package com.kashish.bank.service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.kashish.bank.config.Database;

@Service
public class AccountService {

    public List<Map<String, Object>> getAllAccounts()
            throws SQLException {

        String sql = """
            SELECT
                a.account_no AS accountId,
                c.customer_id AS customerId,
                c.full_name AS customer,
                a.account_type AS accountType,
                a.balance AS balance,
                a.status AS status
            FROM account a
            INNER JOIN customer c
                ON a.customer_id = c.customer_id
            WHERE a.account_no NOT LIKE 'BENCH-%'
            ORDER BY a.created_at DESC
            """;

        return fetchAccounts(sql, null);
    }

    public List<Map<String, Object>> getAccountsByCustomerId(
            Long customerId) throws SQLException {

        String sql = """
            SELECT
                a.account_no AS accountId,
                c.customer_id AS customerId,
                c.full_name AS customer,
                a.account_type AS accountType,
                a.balance AS balance,
                a.status AS status
            FROM account a
            INNER JOIN customer c
                ON a.customer_id = c.customer_id
            WHERE a.customer_id = ?
              AND a.account_no NOT LIKE 'BENCH-%'
            ORDER BY a.created_at DESC
            """;

        return fetchAccounts(sql, customerId);
    }

    /**
     * Blocks an active account by changing its status to FROZEN.
     */
    public void blockAccount(String accountNo)
            throws SQLException {

        String sql = """
            UPDATE account
            SET status = 'FROZEN'
            WHERE account_no = ?
              AND status = 'ACTIVE'
              AND account_no NOT LIKE 'BENCH-%'
            """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, accountNo);

            int updated = statement.executeUpdate();

            if (updated == 0) {
                try (PreparedStatement check =
                        connection.prepareStatement(
                            "SELECT status FROM account WHERE account_no = ?")) {

                    check.setString(1, accountNo);

                    try (ResultSet rs = check.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException(
                                "Account not found.");
                        }

                        if ("FROZEN".equalsIgnoreCase(
                                rs.getString("status"))) {
                            throw new IllegalStateException(
                                "Account is already blocked.");
                        }

                        throw new IllegalStateException(
                            "Account cannot be blocked.");
                    }
                }
            }
        }
    }

    private List<Map<String, Object>> fetchAccounts(
            String sql,
            Long customerId) throws SQLException {

        List<Map<String, Object>> accounts = new ArrayList<>();

        try (Connection connection = Database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            if (customerId != null) {
                statement.setLong(1, customerId);
            }

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {

                    Map<String, Object> account =
                            new LinkedHashMap<>();

                    account.put("accountId",
                            rs.getString("accountId"));

                    account.put("customerId",
                            rs.getLong("customerId"));

                    account.put("customer",
                            rs.getString("customer"));

                    account.put("type",
                            rs.getString("accountType"));

                    BigDecimal balance =
                            rs.getBigDecimal("balance");

                    account.put("balance",
                            balance != null
                                    ? balance
                                    : BigDecimal.ZERO);

                    account.put("status",
                            rs.getString("status"));

                    accounts.add(account);
                }
            }
        }

        return accounts;
    }
}
