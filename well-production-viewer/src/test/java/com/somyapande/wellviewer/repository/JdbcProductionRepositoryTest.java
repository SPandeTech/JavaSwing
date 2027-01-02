package com.somyapande.wellviewer.repository;

import com.somyapande.wellviewer.model.ProductionRecord;
import com.somyapande.wellviewer.model.Well;
import com.somyapande.wellviewer.model.WellStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcProductionRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void readsSampleExtractImportedIntoSqlite() {
        Path dbFile = tempDir.resolve("sample.db");
        try (SqliteDatabase database = SqliteDatabase.open(dbFile)) {
            importSample(database);
            JdbcProductionRepository repo = new JdbcProductionRepository(database);

            assertEquals(12, repo.findAllWells().size());
            Well quebec = repo.findWellById("05-001-06198-00").orElseThrow();
            assertEquals("N Quebec 1", quebec.getName());
            assertEquals("CODL, DKTA", quebec.getField());
            assertEquals(WellStatus.ABANDONED, quebec.getStatus());
            assertNull(quebec.getCompletionDate());

            Well causey = repo.findWellById("05-001-05242-00").orElseThrow();
            assertEquals("Clifford Causey 10", causey.getName());
            assertEquals("INVESTMENT EQUIPMENT LLC", causey.getOperator());
            assertEquals(WellStatus.ACTIVE, causey.getStatus());

            List<ProductionRecord> history = repo.findProductionByWellId("05-001-05242-00");
            assertEquals(12, history.size());
            assertEquals(LocalDate.of(2024, 11, 1), history.get(0).getProductionDate());
            assertEquals(LocalDate.of(2025, 10, 1), history.get(11).getProductionDate());
            assertEquals(51.0 / 23.0, history.get(0).getOilBblPerDay(), 1e-9);
        }
    }

    @Test
    void jdbcResultsMatchCsvRepositoryForTheSampleExtract() {
        InputStream csvForJdbc = sampleStream();
        InputStream csvForRepo = sampleStream();
        CsvProductionRepository csvRepo = new CsvProductionRepository(csvForRepo);

        try (SqliteDatabase database = SqliteDatabase.open(tempDir.resolve("match.db"))) {
            new EcmcSqliteImporter().importCsv(database, csvForJdbc, "sample");
            JdbcProductionRepository jdbcRepo = new JdbcProductionRepository(database);

            assertEquals(csvRepo.findAllWells().size(), jdbcRepo.findAllWells().size());
            for (Well csvWell : csvRepo.findAllWells()) {
                Well jdbcWell = jdbcRepo.findWellById(csvWell.getId()).orElseThrow();
                assertEquals(csvWell.getName(), jdbcWell.getName());
                assertEquals(csvWell.getOperator(), jdbcWell.getOperator());
                assertEquals(csvWell.getField(), jdbcWell.getField());
                assertEquals(csvWell.getLocation(), jdbcWell.getLocation());
                assertEquals(csvWell.getStatus(), jdbcWell.getStatus());
                assertEquals(csvWell.getCompletionDate(), jdbcWell.getCompletionDate());

                List<ProductionRecord> csvHistory = csvRepo.findProductionByWellId(csvWell.getId());
                List<ProductionRecord> jdbcHistory = jdbcRepo.findProductionByWellId(csvWell.getId());
                assertEquals(csvHistory.size(), jdbcHistory.size());
                for (int i = 0; i < csvHistory.size(); i++) {
                    assertEquals(csvHistory.get(i).getProductionDate(), jdbcHistory.get(i).getProductionDate());
                    assertEquals(csvHistory.get(i).getOilBblPerDay(), jdbcHistory.get(i).getOilBblPerDay(), 1e-9);
                    assertEquals(csvHistory.get(i).getGasMscfPerDay(), jdbcHistory.get(i).getGasMscfPerDay(), 1e-9);
                    assertEquals(csvHistory.get(i).getWaterBblPerDay(), jdbcHistory.get(i).getWaterBblPerDay(), 1e-9);
                }
            }
        }
    }

    @Test
    void returnsEmptyProductionHistoryForUnknownWell() {
        try (SqliteDatabase database = SqliteDatabase.open(tempDir.resolve("empty.db"))) {
            importSample(database);
            JdbcProductionRepository repo = new JdbcProductionRepository(database);

            assertTrue(repo.findWellById("05-000-00000-00").isEmpty());
            assertTrue(repo.findWellById(null).isEmpty());
            assertTrue(repo.findWellById("  ").isEmpty());
            assertTrue(repo.findProductionByWellId("05-000-00000-00").isEmpty());
            assertTrue(repo.findProductionByWellId(null).isEmpty());
        }
    }

    @Test
    void sampleImportRecordsMetaSoALaterOpenCanSkip() {
        Path dbFile = tempDir.resolve("once.db");
        try (SqliteDatabase database = SqliteDatabase.open(dbFile)) {
            assertFalse(database.hasImported("sample"));
            new EcmcSqliteImporter().importCsv(database, sampleStream(), "sample");
            assertTrue(database.hasImported("sample"));
        }

        try (SqliteDatabase database = SqliteDatabase.open(dbFile)) {
            assertTrue(database.hasImported("sample"));
            JdbcProductionRepository repo = new JdbcProductionRepository(database);
            assertEquals(12, repo.findAllWells().size());
        }
    }

    @Test
    void bundledImportRunsOnceThenSkipsTheCsv() {
        Path dbFile = tempDir.resolve("bundled.db");
        EcmcSqliteImporter importer = new EcmcSqliteImporter();

        try (SqliteDatabase database = SqliteDatabase.open(dbFile)) {
            assertTrue(importer.importBundledReportIfNeeded(database));
            JdbcProductionRepository repo = new JdbcProductionRepository(database);
            assertEquals(47768, repo.findAllWells().size());
            Well causey = repo.findWellById("05-001-05242-00").orElseThrow();
            assertEquals("Clifford Causey 10", causey.getName());
            assertFalse(repo.findProductionByWellId(causey.getId()).isEmpty());
        }

        try (SqliteDatabase database = SqliteDatabase.open(dbFile)) {
            assertFalse(importer.importBundledReportIfNeeded(database));
            JdbcProductionRepository repo = new JdbcProductionRepository(database);
            assertEquals(47768, repo.findAllWells().size());
        }
    }

    @Test
    void sqliteEnforcesProductionForeignKey() throws SQLException {
        try (SqliteDatabase database = SqliteDatabase.open(tempDir.resolve("fk.db"))) {
            SQLException ex = assertThrows(SQLException.class, () -> {
                try (PreparedStatement statement = database.connection().prepareStatement(
                        """
                                INSERT INTO production
                                    (well_id, production_date, oil_bbl_d, gas_mscf_d, water_bbl_d)
                                VALUES (?, ?, ?, ?, ?)
                                """)) {
                    statement.setString(1, "missing-well");
                    statement.setString(2, "2025-01-01");
                    statement.setDouble(3, 1.0);
                    statement.setDouble(4, 1.0);
                    statement.setDouble(5, 1.0);
                    statement.executeUpdate();
                }
            });
            assertTrue(ex.getMessage().toLowerCase().contains("foreign key"));
        }
    }

    private static void importSample(SqliteDatabase database) {
        new EcmcSqliteImporter().importCsv(database, sampleStream(), "sample");
    }

    private static InputStream sampleStream() {
        InputStream sample = JdbcProductionRepositoryTest.class.getResourceAsStream("/ecmc/ecmc_sample.csv");
        assertNotNull(sample, "classpath fixture /ecmc/ecmc_sample.csv");
        return sample;
    }
}
