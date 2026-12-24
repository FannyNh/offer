package com.thirdmoira.offer_backend.data;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Run against a disposable PostgreSQL database using SCHEMA_TEST_JDBC_URL,
 * SCHEMA_TEST_JDBC_USER and SCHEMA_TEST_JDBC_PASSWORD. Each test owns a schema.
 */
@EnabledIfEnvironmentVariable(named = "SCHEMA_TEST_JDBC_URL", matches = ".+")
class TaxSchemaMigrationTest {
    private Connection connection;
    private String schema;

    @BeforeEach
    void createSchema() throws SQLException {
        connection = DriverManager.getConnection(
                System.getenv("SCHEMA_TEST_JDBC_URL"),
                System.getenv().getOrDefault("SCHEMA_TEST_JDBC_USER", "postgres"),
                System.getenv().getOrDefault("SCHEMA_TEST_JDBC_PASSWORD", "postgres"));
        schema = "schema_test_" + UUID.randomUUID().toString().replace("-", "");
        execute("CREATE SCHEMA " + schema);
        execute("SET search_path TO " + schema);
    }

    @AfterEach
    void dropSchema() throws SQLException {
        if (connection != null) {
            try {
                if (schema != null) {
                    execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
                }
            } finally {
                connection.close();
            }
        }
    }

    @Test
    void freshSchemaEnforcesTaxOwnershipAndKeepsUnitsGlobalAndOptional() throws SQLException {
        migrate();
        execute("INSERT INTO users (id, email) VALUES (1, 'one@example.invalid'), (2, 'two@example.invalid')");
        execute("INSERT INTO taxes (id, user_id, name, rate) VALUES (10, 1, 'VAT', 8.10), (20, 2, 'Other', 5.00)");
        execute("INSERT INTO units (id, code, label) VALUES (1, 'hour', 'Hour')");
        execute("INSERT INTO services (id, user_id, title, base_price, unit_id, default_tax_id) VALUES "
                + "(1, 1, 'First', 10, 1, 10), (2, 2, 'Second', 10, 1, 20), "
                + "(3, 1, 'Legacy taxless', 10, NULL, NULL)");
        execute("UPDATE users SET default_tax_id = 10 WHERE id = 1");
        migrate();

        assertEquals(2, count("SELECT count(*) FROM services WHERE unit_id = 1"));
        assertEquals(1, count("SELECT count(*) FROM services WHERE unit_id IS NULL AND default_tax_id IS NULL"));
        assertEquals(1, count("SELECT count(*) FROM users WHERE id = 1 AND default_tax_id = 10"));
        assertRejected("23514", "INSERT INTO taxes (id, rate) VALUES (30, 2)");
        assertRejected("23503", "UPDATE users SET default_tax_id = 20 WHERE id = 1");
        assertRejected("23503", "UPDATE users SET default_tax_id = 999 WHERE id = 1");
        assertRejected("23503", "UPDATE services SET default_tax_id = 20 WHERE id = 1");
        assertRejected("23503", "UPDATE services SET user_id = 2 WHERE id = 1");
        assertRejected("23514", "UPDATE services SET user_id = NULL WHERE id = 1");
        assertRejected("23503", "UPDATE services SET unit_id = 999 WHERE id = 1");
        execute("UPDATE users SET default_tax_id = NULL WHERE id = 1");
        assertEquals(1, count("SELECT count(*) FROM users WHERE id = 1 AND default_tax_id IS NULL"));
    }

    @Test
    void upgradesLegacySchemaRepeatedlyWithoutChangingTaxValuesOrTaxlessServices() throws SQLException {
        createLegacySchema();
        execute("INSERT INTO users (id, email) VALUES (1, 'one@example.invalid')");
        execute("INSERT INTO taxes (id, user_id, name, rate) VALUES (10, 1, 'Precise', 19.875)");
        execute("INSERT INTO services (id, user_id, title, base_price, default_tax_id) VALUES "
                + "(1, 1, 'Taxed', 10, 10), (2, 1, 'Taxless', 10, NULL)");

        migrate();
        migrate();

        assertEquals(0, new BigDecimal("19.875").compareTo(rate(10)));
        assertEquals(1, count("SELECT count(*) FROM services WHERE id = 2 AND default_tax_id IS NULL"));
        assertEquals(1, count("SELECT count(*) FROM users WHERE id = 1 AND default_tax_id IS NULL"));
        execute("UPDATE users SET default_tax_id = 10 WHERE id = 1");
    }

    @Test
    void preservesLegacyOwnershipConflictsAndRejectsNewOnes() throws SQLException {
        createLegacySchema();
        execute("INSERT INTO users (id, email) VALUES (1, 'one@example.invalid'), (2, 'two@example.invalid')");
        execute("INSERT INTO taxes (id, user_id, rate) VALUES (10, 2, 19.875)");
        execute("INSERT INTO services (id, user_id, title, base_price, default_tax_id) VALUES (1, 1, 'Conflict', 10, 10)");
        execute("ALTER TABLE users ADD COLUMN default_tax_id INT");
        execute("UPDATE users SET default_tax_id = 20 WHERE id = 1");
        execute("INSERT INTO taxes (id, user_id, rate) VALUES (20, 2, 10.00)");

        migrate();
        migrate();
        assertEquals(0, new BigDecimal("19.875").compareTo(rate(10)));
        assertEquals(1, count("SELECT count(*) FROM services WHERE id = 1 AND default_tax_id = 10"));
        assertEquals(1, count("SELECT count(*) FROM users WHERE id = 1 AND default_tax_id = 20"));
        assertRejected("23503", "UPDATE services SET default_tax_id = 999 WHERE id = 1");
        assertRejected("23503", "INSERT INTO services (id, user_id, title, base_price, default_tax_id) VALUES (2, 1, 'New conflict', 10, 10)");
        assertRejected("23503", "UPDATE users SET default_tax_id = 10 WHERE id = 1");
    }

    @Test
    void preservesLegacyNullOwnedTaxesAndRejectsNewNullOwnership() throws SQLException {
        createLegacySchema();
        execute("INSERT INTO users (id, email) VALUES (1, 'one@example.invalid')");
        execute("INSERT INTO taxes (id, user_id, rate) VALUES (10, NULL, 19.875)");

        migrate();
        migrate();
        assertEquals(0, new BigDecimal("19.875").compareTo(rate(10)));
        assertEquals(1, count("SELECT count(*) FROM taxes WHERE id = 10 AND user_id IS NULL"));
        assertRejected("23514", "INSERT INTO taxes (id, user_id, rate) VALUES (11, NULL, 5.00)");
        assertRejected("23503", "INSERT INTO taxes (id, user_id, rate) VALUES (12, 999, 5.00)");
    }

    @Test
    void upgradesAnExistingDefaultColumnWithoutReassigningIt() throws SQLException {
        createLegacySchema();
        execute("ALTER TABLE users ADD COLUMN default_tax_id INT");
        execute("INSERT INTO users (id, email) VALUES (1, 'one@example.invalid'), (2, 'two@example.invalid')");
        execute("INSERT INTO taxes (id, user_id, rate) VALUES (10, 1, 19.875), (20, 2, 5)");
        execute("UPDATE users SET default_tax_id = 20 WHERE id = 1");

        migrate();
        assertEquals(1, count("SELECT count(*) FROM users WHERE id = 1 AND default_tax_id = 20"));
        assertEquals(0, new BigDecimal("19.875").compareTo(rate(10)));
        execute("UPDATE users SET default_tax_id = 10 WHERE id = 1");
        assertEquals(1, count("SELECT count(*) FROM users WHERE id = 1 AND default_tax_id = 10"));
        migrate();
        assertEquals(1, count("SELECT count(*) FROM users WHERE id = 1 AND default_tax_id = 10"));
    }

    private void createLegacySchema() throws SQLException {
        migrate();
        execute("ALTER TABLE users DROP CONSTRAINT fk_user_default_tax");
        execute("ALTER TABLE services DROP CONSTRAINT fk_service_tax, DROP CONSTRAINT ck_service_tax_owner");
        execute("ALTER TABLE services ADD CONSTRAINT fk_service_tax FOREIGN KEY (default_tax_id) REFERENCES taxes(id)");
        execute("DROP INDEX uq_taxes_id_user");
        execute("ALTER TABLE users DROP COLUMN default_tax_id");
        execute("ALTER TABLE taxes DROP CONSTRAINT IF EXISTS ck_taxes_user_required");
        execute("ALTER TABLE taxes ALTER COLUMN user_id DROP NOT NULL, ALTER COLUMN rate TYPE NUMERIC(8,3)");
    }

    private void migrate() {
        ScriptUtils.executeSqlScript(connection, new ClassPathResource("init.sql"));
    }

    private void execute(String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private int count(String sql) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            assertTrue(result.next());
            return result.getInt(1);
        }
    }

    private BigDecimal rate(int id) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT rate FROM taxes WHERE id = " + id)) {
            assertTrue(result.next());
            return result.getBigDecimal(1);
        }
    }

    private void assertRejected(String sqlState, String sql) {
        SQLException error = assertThrows(SQLException.class, () -> execute(sql));
        assertEquals(sqlState, error.getSQLState());
    }
}
