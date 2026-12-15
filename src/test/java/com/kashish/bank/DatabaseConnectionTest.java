
package com.kashish.bank;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import org.junit.jupiter.api.Test;

import com.kashish.bank.config.Database;

class DatabaseConnectionTest {

    @Test
    void shouldConnectToTestDatabase() throws Exception {

        try (Connection connection = Database.getConnection()) {

            assertNotNull(connection);
            assertFalse(connection.isClosed());

            try (Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery("SELECT DATABASE()")) {

                assertNotNull(result);
                assertEquals(true, result.next());

                String databaseName = result.getString(1);

                assertEquals(
                    "bankdb_test",
                    databaseName,
                    "Application must connect to bankdb_test only"
                );

                System.out.println("Connected database: " + databaseName);
            }
        }
    }
}
