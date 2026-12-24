package com.thirdmoira.offer_backend.data;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "SCHEMA_TEST_JDBC_URL", matches = ".+")
class UnitPostgresConcurrencyTest {
    private String schema;
    private String jdbcUrl;
    private String jdbcUser;
    private String jdbcPassword;

    @BeforeEach
    void setUp() throws SQLException {
        jdbcUrl = System.getenv("SCHEMA_TEST_JDBC_URL");
        jdbcUser = System.getenv().getOrDefault("SCHEMA_TEST_JDBC_USER", "postgres");
        jdbcPassword = System.getenv().getOrDefault("SCHEMA_TEST_JDBC_PASSWORD", "postgres");
        Connection connection = DriverManager.getConnection(jdbcUrl, jdbcUser, jdbcPassword);
        schema = "unit_test_" + UUID.randomUUID().toString().replace("-", "");
        try {
            execute(connection, "CREATE SCHEMA " + schema);
            execute(connection, "SET search_path TO " + schema);
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("init.sql"));
        } finally {
            connection.close();
        }
    }

    @AfterEach
    void tearDown() throws SQLException {
        try (Connection connection = DriverManager.getConnection(jdbcUrl, jdbcUser, jdbcPassword)) {
            if (schema != null) {
                execute(connection, "DROP SCHEMA IF EXISTS " + schema + " CASCADE");
            }
        }
    }

    @Test
    void concurrentSameCodeAndLabelDeduplicatesAtomically() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<RequestResult> results = new ArrayList<>();
        try {
            List<Future<RequestResult>> futures = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                futures.add(pool.submit(() -> createOrGet("hour", "Hour")));
            }
            for (Future<RequestResult> future : futures) {
                results.add(future.get());
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(1, count("SELECT count(*) FROM units WHERE code = 'hour'"));
        long id = results.getFirst().unit().id();
        assertTrue(results.stream().allMatch(row -> row.unit().id() == id && "Hour".equals(row.unit().label())));
    }

    @Test
    void concurrentDifferentLabelsSurfaceBusinessConflict() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<RequestResult> first = pool.submit(() -> createOrGet("day", "Day"));
        Future<RequestResult> second = pool.submit(() -> createOrGet("day", "Semaine"));
        try {
            RequestResult firstResult = first.get();
            RequestResult secondResult = second.get();
            assertEquals(1, count("SELECT count(*) FROM units WHERE code = 'day'"));
            assertEquals(firstResult.unit().id(), secondResult.unit().id());
            long mismatchCount = List.of(firstResult, secondResult).stream()
                    .filter(result -> !result.requestedLabel().equals(result.unit().label()))
                    .count();
            assertEquals(1L, mismatchCount);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void insertConflictCommittedMidStatementIsVisibleWithFollowUpSelect() throws Exception {
        try (Connection first = DriverManager.getConnection(jdbcUrl, jdbcUser, jdbcPassword);
             Connection second = DriverManager.getConnection(jdbcUrl, jdbcUser, jdbcPassword)) {
            execute(first, "SET search_path TO " + schema);
            execute(second, "SET search_path TO " + schema);
            first.setAutoCommit(false);
            second.setAutoCommit(false);
            execute(second, "SET lock_timeout = '2s'");
            long secondPid = backendPid(second);

            long insertedId;
            try (PreparedStatement insert = first.prepareStatement(
                    "INSERT INTO units (code, label) VALUES (?, ?) RETURNING id")) {
                insert.setString(1, "week");
                insert.setString(2, "Week");
                try (ResultSet result = insert.executeQuery()) {
                    result.next();
                    insertedId = result.getLong(1);
                }
            }

            ExecutorService pool = Executors.newSingleThreadExecutor();
            try {
                Future<RequestResult> blocked = pool.submit(() -> createOrGet(second, "week", "Week"));
                assertTrue(waitingForLock(secondPid));
                first.commit();
                RequestResult result = blocked.get(10, TimeUnit.SECONDS);
                second.commit();
                assertEquals(insertedId, result.unit().id());
                assertEquals(1, count("SELECT count(*) FROM units WHERE code = 'week'"));
            } finally {
                pool.shutdownNow();
                safeRollback(first);
                safeRollback(second);
                first.setAutoCommit(true);
                second.setAutoCommit(true);
            }
        }
    }

    private RequestResult createOrGet(String code, String label) throws SQLException {
        try (Connection connection = DriverManager.getConnection(jdbcUrl, jdbcUser, jdbcPassword)) {
            execute(connection, "SET search_path TO " + schema);
            return createOrGet(connection, code, label);
        }
    }

    private RequestResult createOrGet(Connection connection, String code, String label) throws SQLException {
        String insertSql = """
                INSERT INTO units (code, label)
                VALUES (?, ?)
                ON CONFLICT (code) DO NOTHING
                RETURNING id, code, label
                """;
        try (PreparedStatement insert = connection.prepareStatement(insertSql)) {
            insert.setString(1, code);
            insert.setString(2, label);
            try (ResultSet inserted = insert.executeQuery()) {
                if (inserted.next()) {
                    return new RequestResult(label, new UnitRow(
                            inserted.getLong("id"),
                            inserted.getString("code"),
                            inserted.getString("label")));
                }
            }
        }

        try (PreparedStatement select = connection.prepareStatement("SELECT id, code, label FROM units WHERE code = ?")) {
            select.setString(1, code);
            try (ResultSet selected = select.executeQuery()) {
                assertTrue(selected.next());
                return new RequestResult(label, new UnitRow(
                        selected.getLong("id"),
                        selected.getString("code"),
                        selected.getString("label")));
            }
        }
    }

    private boolean waitingForLock(long backendPid) throws SQLException, InterruptedException {
        for (int i = 0; i < 50; i++) {
            try (Connection inspector = DriverManager.getConnection(jdbcUrl, jdbcUser, jdbcPassword);
                 PreparedStatement statement = inspector.prepareStatement("""
                         SELECT EXISTS (
                             SELECT 1
                             FROM pg_stat_activity
                             WHERE pid = ?
                               AND wait_event_type = 'Lock'
                               AND state = 'active'
                         )
                         """)) {
                statement.setLong(1, backendPid);
                try (ResultSet result = statement.executeQuery()) {
                    if (result.next() && result.getBoolean(1)) {
                        return true;
                    }
                }
            }
            Thread.sleep(100);
        }
        return false;
    }

    private long backendPid(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT pg_backend_pid()")) {
            assertTrue(resultSet.next());
            return resultSet.getLong(1);
        }
    }

    private void safeRollback(Connection connection) {
        try {
            if (!connection.getAutoCommit()) {
                connection.rollback();
            }
        } catch (SQLException ignored) {
        }
    }

    private int count(String sql) throws SQLException {
        try (Connection connection = DriverManager.getConnection(jdbcUrl, jdbcUser, jdbcPassword)) {
            execute(connection, "SET search_path TO " + schema);
            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery(sql)) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        }
    }

    private void execute(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private record RequestResult(String requestedLabel, UnitRow unit) { }
    private record UnitRow(long id, String code, String label) { }
}
