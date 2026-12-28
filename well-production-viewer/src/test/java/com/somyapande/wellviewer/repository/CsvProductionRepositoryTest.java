package com.somyapande.wellviewer.repository;

import com.somyapande.wellviewer.model.ProductionRecord;
import com.somyapande.wellviewer.model.Well;
import com.somyapande.wellviewer.model.WellStatus;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvProductionRepositoryTest {

    private static final String WELLS_HEADER =
            "id,name,field,location,status,completion_date\n";
    private static final String PROD_HEADER =
            "well_id,production_date,oil_bbl_d,gas_mscf_d,water_bbl_d\n";

    @Test
    void loadsWellsAndProductionFromClasspathResources() {
        CsvProductionRepository repo = new CsvProductionRepository();

        List<Well> wells = repo.findAllWells();
        assertEquals(10, wells.size());
        Well eagleFord = repo.findWellById("42-501-41201").orElseThrow();
        assertEquals(WellStatus.ACTIVE, eagleFord.getStatus());
        assertEquals("", eagleFord.getOperator());
        assertEquals(LocalDate.of(2019, 3, 15), eagleFord.getCompletionDate());

        List<ProductionRecord> history = repo.findProductionByWellId("42-501-41201");
        assertEquals(12, history.size());
        assertTrue(history.get(0).getProductionDate().isBefore(history.get(11).getProductionDate())
                || history.get(0).getProductionDate().isEqual(history.get(11).getProductionDate()));
    }

    @Test
    void returnsEmptyProductionHistoryWhenWellHasNoRows() {
        String wells = WELLS_HEADER
                + "W-1,Lone Star 1,Test Field,Test County TX,ACTIVE,2020-01-01\n";
        String production = PROD_HEADER;

        CsvProductionRepository repo = new CsvProductionRepository(stream(wells), stream(production));

        assertEquals(1, repo.findAllWells().size());
        assertTrue(repo.findProductionByWellId("W-1").isEmpty());
    }

    @Test
    void rejectsMalformedWellStatus() {
        String wells = WELLS_HEADER
                + "W-1,Lone Star 1,Test Field,Test County TX,RUNNING,2020-01-01\n";
        String production = PROD_HEADER;

        DataAccessException ex = assertThrows(
                DataAccessException.class,
                () -> new CsvProductionRepository(stream(wells), stream(production)));
        assertTrue(ex.getMessage().contains("line 2"));
    }

    @Test
    void rejectsMalformedProductionDate() {
        String wells = WELLS_HEADER
                + "W-1,Lone Star 1,Test Field,Test County TX,ACTIVE,2020-01-01\n";
        String production = PROD_HEADER
                + "W-1,13/01/2024,10.0,20.0,1.0\n";

        DataAccessException ex = assertThrows(
                DataAccessException.class,
                () -> new CsvProductionRepository(stream(wells), stream(production)));
        assertTrue(ex.getMessage().toLowerCase().contains("production.csv"));
    }

    @Test
    void rejectsWrongColumnCount() {
        String wells = WELLS_HEADER
                + "W-1,Lone Star 1,ACTIVE\n";
        String production = PROD_HEADER;

        assertThrows(
                DataAccessException.class,
                () -> new CsvProductionRepository(stream(wells), stream(production)));
    }

    private static ByteArrayInputStream stream(String content) {
        return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
    }
}
