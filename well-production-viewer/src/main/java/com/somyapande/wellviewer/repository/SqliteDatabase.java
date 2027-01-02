package com.somyapande.wellviewer.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;

/**
 * Opens a SQLite file, turns on foreign keys, and applies the portable schema.
 * <p>
 * SQLite ignores {@code FOREIGN KEY} unless the connection runs
 * {@code PRAGMA foreign_keys = ON}. That pragma stays here, not in
 * {@code V1__create_schema.sql}, so the script can also run on PostgreSQL.
 */
public final class SqliteDatabase implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(SqliteDatabase.class);
    static final String SCHEMA_RESOURCE = "/db/V1__create_schema.sql";

    private final Path path;
    private final Connection connection;

    private SqliteDatabase(Path path, Connection connection) {
        this.path = path;
        this.connection = connection;
    }

    /**
     * Default file: {@code ~/.well-production-viewer/production.db}.
     * Override with {@code -Dwellviewer.sqlite.path=/absolute/or/relative/file.db}.
     */
    public static Path defaultPath() {
        String override = System.getProperty("wellviewer.sqlite.path");
        if (override != null && !override.isBlank()) {
            return Path.of(override);
        }
        return Path.of(System.getProperty("user.home"), ".well-production-viewer", "production.db");
    }

    public static SqliteDatabase openDefault() {
        return open(defaultPath());
    }

    /**
     * Opens {@code path}, creating parent directories and the schema when needed.
     */
    public static SqliteDatabase open(Path path) {
        Objects.requireNonNull(path, "path");
        Path absolute = path.toAbsolutePath();
        try {
            Path parent = absolute.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
        } catch (IOException e) {
            throw new DataAccessException("Could not create directory for " + absolute, e);
        }

        String url = "jdbc:sqlite:" + absolute;
        try {
            Connection connection = DriverManager.getConnection(url);
            SqliteDatabase database = new SqliteDatabase(absolute, connection);
            database.configureConnection();
            database.applySchemaIfNeeded();
            database.ensureImportMetaTable();
            log.info("Opened SQLite database {}", absolute);
            return database;
        } catch (SQLException e) {
            throw new DataAccessException("Could not open SQLite database " + absolute, e);
        }
    }

    public Path getPath() {
        return path;
    }

    Connection connection() {
        return connection;
    }

    boolean hasImported(String sourceId) {
        try (var statement = connection.prepareStatement(
                "SELECT 1 FROM import_meta WHERE source = ?")) {
            statement.setString(1, sourceId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read import_meta", e);
        }
    }

    void markImported(String sourceId, int wellCount, int productionCount) {
        try (var statement = connection.prepareStatement(
                """
                        INSERT OR REPLACE INTO import_meta
                            (source, imported_at, well_count, production_count)
                        VALUES (?, datetime('now'), ?, ?)
                        """)) {
            statement.setString(1, sourceId);
            statement.setInt(2, wellCount);
            statement.setInt(3, productionCount);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not record import_meta for " + sourceId, e);
        }
    }

    private void configureConnection() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
            statement.execute("PRAGMA journal_mode = WAL");
        }
    }

    private void applySchemaIfNeeded() throws SQLException {
        if (tableExists("wells") && tableExists("production")) {
            return;
        }
        if (tableExists("wells") || tableExists("production")) {
            throw new DataAccessException(
                    "SQLite database " + path + " is missing wells or production; delete the file and relaunch");
        }
        SqlScripts.executeClasspath(connection, SCHEMA_RESOURCE);
        log.info("Applied {}", SCHEMA_RESOURCE);
    }

    private void ensureImportMetaTable() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS import_meta (
                        source TEXT NOT NULL PRIMARY KEY,
                        imported_at TEXT NOT NULL,
                        well_count INTEGER NOT NULL,
                        production_count INTEGER NOT NULL
                    )
                    """);
        }
    }

    private boolean tableExists(String tableName) throws SQLException {
        try (var statement = connection.prepareStatement(
                "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?")) {
            statement.setString(1, tableName);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next();
            }
        }
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            log.warn("Could not close SQLite database {}", path, e);
        }
    }
}
