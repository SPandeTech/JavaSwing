package com.somyapande.wellviewer.repository;

import com.somyapande.wellviewer.model.ProductionRecord;
import com.somyapande.wellviewer.model.Well;
import com.somyapande.wellviewer.model.WellStatus;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvProductionRepositoryTest {

    @Test
    void loadsWellsAndProductionFromBundled2025Report() {
        CsvProductionRepository repo = new CsvProductionRepository();

        List<Well> wells = repo.findAllWells();
        assertEquals(47768, wells.size());

        Well causey = repo.findWellById("05-001-05242-00").orElseThrow();
        assertEquals("Clifford Causey 10", causey.getName());
        assertEquals("INVESTMENT EQUIPMENT LLC", causey.getOperator());
        assertEquals("DSND", causey.getField());
        assertEquals(WellStatus.ACTIVE, causey.getStatus());
        assertNull(causey.getCompletionDate());
        assertEquals("Colorado (County 001)", causey.getLocation());

        List<ProductionRecord> history = repo.findProductionByWellId(causey.getId());
        assertFalse(history.isEmpty());
        assertTrue(history.get(0).getProductionDate().isBefore(history.get(history.size() - 1).getProductionDate())
                || history.get(0).getProductionDate().isEqual(history.get(history.size() - 1).getProductionDate()));

        assertTrue(wells.stream().anyMatch(well -> well.getName().contains(",")),
                "full report includes well names with commas, such as Horth, R. 1");
    }

    @Test
    void loadsSampleExtractAndKeepsHistorySorted() {
        InputStream sample = CsvProductionRepositoryTest.class.getResourceAsStream("/ecmc/ecmc_sample.csv");
        assertNotNull(sample, "classpath fixture /ecmc/ecmc_sample.csv");

        CsvProductionRepository repo = new CsvProductionRepository(sample);

        assertEquals(12, repo.findAllWells().size());
        Well quebec = repo.findWellById("05-001-06198-00").orElseThrow();
        assertEquals("N Quebec 1", quebec.getName());
        assertEquals("CODL, DKTA", quebec.getField());
        assertEquals(WellStatus.ABANDONED, quebec.getStatus());

        List<ProductionRecord> history = repo.findProductionByWellId("05-001-05242-00");
        assertEquals(12, history.size());
        assertEquals(LocalDate.of(2024, 11, 1), history.get(0).getProductionDate());
        assertEquals(LocalDate.of(2025, 10, 1), history.get(11).getProductionDate());
        assertEquals(51.0 / 23.0, history.get(0).getOilBblPerDay(), 1e-9);
    }

    @Test
    void returnsEmptyProductionHistoryForUnknownWell() {
        InputStream sample = CsvProductionRepositoryTest.class.getResourceAsStream("/ecmc/ecmc_sample.csv");
        assertNotNull(sample);

        CsvProductionRepository repo = new CsvProductionRepository(sample);

        assertTrue(repo.findWellById("05-000-00000-00").isEmpty());
        assertTrue(repo.findProductionByWellId("05-000-00000-00").isEmpty());
        assertTrue(repo.findProductionByWellId(null).isEmpty());
    }

    @Test
    void rejectsMalformedEcmcCsv() {
        String csv = "ReportMonth,ReportYear,DaysProduced\n1,2025,1\n";

        DataAccessException ex = assertThrows(
                DataAccessException.class,
                () -> new CsvProductionRepository(stream(csv)));
        assertTrue(ex.getMessage().contains("OpName"));
    }

    private static ByteArrayInputStream stream(String content) {
        return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
    }
}
