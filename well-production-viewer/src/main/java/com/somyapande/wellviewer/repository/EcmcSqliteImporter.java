package com.somyapande.wellviewer.repository;

import com.somyapande.wellviewer.ecmc.EcmcCsvParser;
import com.somyapande.wellviewer.ecmc.EcmcParseResult;
import com.somyapande.wellviewer.model.ProductionRecord;
import com.somyapande.wellviewer.model.Well;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Objects;

/**
 * One-time load of an ECMC production CSV into SQLite.
 * <p>
 * The first launch parses the bundled report and inserts wells and monthly
 * rates. Later launches see a row in {@code import_meta} and skip the CSV.
 * A failed import rolls back, so the next launch retries.
 */
public final class EcmcSqliteImporter {

    private static final Logger log = LoggerFactory.getLogger(EcmcSqliteImporter.class);
    private static final int BATCH_SIZE = 500;

    private static final String INSERT_WELL = """
            INSERT INTO wells (id, name, operator, field, location, status, completion_date)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String INSERT_PRODUCTION = """
            INSERT INTO production (well_id, production_date, oil_bbl_d, gas_mscf_d, water_bbl_d)
            VALUES (?, ?, ?, ?, ?)
            """;

    /**
     * Imports the bundled 2025 report when this database has not stored it yet.
     *
     * @return {@code true} if this call parsed the CSV and wrote rows
     */
    public boolean importBundledReportIfNeeded(SqliteDatabase database) {
        Objects.requireNonNull(database, "database");
        if (database.hasImported(BundledEcmcReport.SOURCE_ID)) {
            log.info("SQLite already contains {}; skipping CSV import", BundledEcmcReport.SOURCE_ID);
            return false;
        }
        importCsv(database, BundledEcmcReport.openCsv(), BundledEcmcReport.SOURCE_ID);
        return true;
    }

    /**
     * Parses {@code ecmcCsv} and replaces wells/production for {@code sourceId}.
     * The stream is closed by the parser.
     */
    public void importCsv(SqliteDatabase database, InputStream ecmcCsv, String sourceId) {
        Objects.requireNonNull(database, "database");
        Objects.requireNonNull(ecmcCsv, "ecmcCsv");
        Objects.requireNonNull(sourceId, "sourceId");

        log.info("Importing ECMC CSV into SQLite ({})", sourceId);
        EcmcParseResult parsed = new EcmcCsvParser().parse(ecmcCsv);
        Connection connection = database.connection();
        boolean originalAutoCommit;
        try {
            originalAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
        } catch (SQLException e) {
            throw new DataAccessException("Could not start SQLite import transaction", e);
        }

        try {
            clearImportedRows(connection);
            insertWells(connection, parsed);
            insertProduction(connection, parsed);
            database.markImported(
                    sourceId,
                    parsed.getWells().size(),
                    parsed.getProductionRecords().size());
            connection.commit();
            log.info("Imported {} wells and {} production rows into SQLite",
                    parsed.getWells().size(), parsed.getProductionRecords().size());
        } catch (SQLException | RuntimeException e) {
            rollbackQuietly(connection);
            if (e instanceof DataAccessException dataAccessException) {
                throw dataAccessException;
            }
            throw new DataAccessException("Failed to import ECMC CSV into SQLite", e);
        } finally {
            restoreAutoCommit(connection, originalAutoCommit);
        }
    }

    private static void clearImportedRows(Connection connection) throws SQLException {
        try (var statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM production");
            statement.executeUpdate("DELETE FROM wells");
        }
    }

    private static void insertWells(Connection connection, EcmcParseResult parsed) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_WELL)) {
            int pending = 0;
            for (Well well : parsed.getWells()) {
                statement.setString(1, well.getId());
                statement.setString(2, well.getName());
                statement.setString(3, well.getOperator());
                statement.setString(4, well.getField());
                statement.setString(5, well.getLocation());
                statement.setString(6, well.getStatus().name());
                if (well.getCompletionDate() == null) {
                    statement.setNull(7, Types.VARCHAR);
                } else {
                    statement.setString(7, well.getCompletionDate().toString());
                }
                statement.addBatch();
                pending++;
                if (pending >= BATCH_SIZE) {
                    statement.executeBatch();
                    pending = 0;
                }
            }
            if (pending > 0) {
                statement.executeBatch();
            }
        }
    }

    private static void insertProduction(Connection connection, EcmcParseResult parsed) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_PRODUCTION)) {
            int pending = 0;
            for (ProductionRecord record : parsed.getProductionRecords()) {
                statement.setString(1, record.getWellId());
                statement.setString(2, record.getProductionDate().toString());
                statement.setDouble(3, record.getOilBblPerDay());
                statement.setDouble(4, record.getGasMscfPerDay());
                statement.setDouble(5, record.getWaterBblPerDay());
                statement.addBatch();
                pending++;
                if (pending >= BATCH_SIZE) {
                    statement.executeBatch();
                    pending = 0;
                }
            }
            if (pending > 0) {
                statement.executeBatch();
            }
        }
    }

    private static void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException e) {
            log.warn("Could not roll back failed SQLite import", e);
        }
    }

    private static void restoreAutoCommit(Connection connection, boolean originalAutoCommit) {
        try {
            connection.setAutoCommit(originalAutoCommit);
        } catch (SQLException e) {
            log.warn("Could not restore SQLite auto-commit after import", e);
        }
    }
}
