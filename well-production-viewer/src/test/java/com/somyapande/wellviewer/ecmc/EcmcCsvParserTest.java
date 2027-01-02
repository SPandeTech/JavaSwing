package com.somyapande.wellviewer.ecmc;

import com.somyapande.wellviewer.model.ProductionRecord;
import com.somyapande.wellviewer.model.Well;
import com.somyapande.wellviewer.model.WellStatus;
import com.somyapande.wellviewer.repository.DataAccessException;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EcmcCsvParserTest {

    private static final String HEADER =
            "ReportMonth,ReportYear,DaysProduced,OpName,ApiCountyCode,ApiSequenceNumber,"
                    + "ApiSidetrack,Well,WellStatus,FormationCode,OilProduced,GasProduced,WaterProduced\n";

    @Test
    void quotedCommasStayInsideFieldsAndPaddingIsTrimmed() {
        String csv = HEADER
                + "1,2025,10,\"ACME, LLC\",001,00001,00,\"Pad 1, Well A\",PR,\"DSND  \",100,50,25\n";

        EcmcParseResult result = parse(csv);
        Well well = result.getWells().get(0);

        assertEquals("05-001-00001-00", well.getId());
        assertEquals("ACME, LLC", well.getOperator());
        assertEquals("Pad 1, Well A", well.getName());
        assertEquals("DSND", well.getField());
        assertEquals("Colorado (County 001)", well.getLocation());
        assertEquals(WellStatus.ACTIVE, well.getStatus());
        assertNull(well.getCompletionDate());

        ProductionRecord month = result.findProductionByWellId(well.getId()).get(0);
        assertEquals(LocalDate.of(2025, 1, 1), month.getProductionDate());
        assertEquals(10.0, month.getOilBblPerDay(), 1e-9);
        assertEquals(5.0, month.getGasMscfPerDay(), 1e-9);
        assertEquals(2.5, month.getWaterBblPerDay(), 1e-9);
    }

    @Test
    void unquotedPaddingAndLiteralNullBecomeACleanRate() {
        // Same shape as the real extract: formation padded with spaces, gas cell is NULL.
        String csv = HEADER
                + "11,2024,23,INVESTMENT EQUIPMENT LLC,001,05242,00,Clifford Causey 10,PR,DSND  ,51,NULL,100\n";

        EcmcParseResult result = parse(csv);
        Well well = result.findWellById("05-001-05242-00").orElseThrow();
        assertEquals("DSND", well.getField());

        ProductionRecord month = result.findProductionByWellId(well.getId()).get(0);
        assertEquals(51.0 / 23.0, month.getOilBblPerDay(), 1e-9);
        assertEquals(0.0, month.getGasMscfPerDay(), 0.0);
        assertEquals(100.0 / 23.0, month.getWaterBblPerDay(), 1e-9);
    }

    @Test
    void blankAndLowerCaseNullVolumesAreZero() {
        String csv = HEADER
                + "4,2025,10,Op,001,00008,00,Null Vol 1,PR,DSND,30,null,\n";

        ProductionRecord month = onlyMonth(parse(csv));
        assertEquals(3.0, month.getOilBblPerDay(), 1e-9);
        assertEquals(0.0, month.getGasMscfPerDay(), 0.0);
        assertEquals(0.0, month.getWaterBblPerDay(), 0.0);
    }

    @Test
    void zeroOrNullDaysStayAtZeroRateWhenVolumeIsPresent() {
        String csv = HEADER
                + "4,2025,0,Op,001,00008,00,Zero Days,SI,DSND,50,10,5\n"
                + "5,2025,NULL,Op,001,00008,00,Zero Days,SI,DSND,80,10,4\n";

        List<ProductionRecord> history = parse(csv).findProductionByWellId("05-001-00008-00");
        assertEquals(2, history.size());
        for (ProductionRecord month : history) {
            assertEquals(0.0, month.getOilBblPerDay(), 0.0);
            assertEquals(0.0, month.getGasMscfPerDay(), 0.0);
            assertEquals(0.0, month.getWaterBblPerDay(), 0.0);
            assertFalse(Double.isNaN(month.getOilBblPerDay()));
            assertFalse(Double.isInfinite(month.getOilBblPerDay()));
        }
    }

    @Test
    void multiZoneRowsSumVolumesTakeMaxDaysAndJoinFormations() {
        // DKTA is listed first on purpose: the field is alphabetical, not file order.
        // The second row is the same month, so its name/status win, and its days (4)
        // do not replace the greater day count (10).
        String csv = HEADER
                + "1,2025,10,Early Op,001,06198,00,Early Name,PR,DKTA,100,0,40\n"
                + "1,2025,4,Late Op,001,06198,00,N Quebec 1,PA,CODL  ,20,10,2\n";

        EcmcParseResult result = parse(csv);
        Well well = result.findWellById("05-001-06198-00").orElseThrow();
        assertEquals("N Quebec 1", well.getName());
        assertEquals("Late Op", well.getOperator());
        assertEquals(WellStatus.ABANDONED, well.getStatus());
        assertEquals("CODL, DKTA", well.getField());
        assertNull(well.getCompletionDate());

        List<ProductionRecord> history = result.findProductionByWellId(well.getId());
        assertEquals(1, history.size());
        ProductionRecord month = history.get(0);
        assertEquals(LocalDate.of(2025, 1, 1), month.getProductionDate());
        assertEquals(120.0 / 10.0, month.getOilBblPerDay(), 1e-9);
        assertEquals(10.0 / 10.0, month.getGasMscfPerDay(), 1e-9);
        assertEquals(42.0 / 10.0, month.getWaterBblPerDay(), 1e-9);
    }

    @Test
    void latestMonthWinsEvenWhenItAppearsFirstInTheFile() {
        String csv = HEADER
                + "2,2025,10,Late Op,001,00003,00,Late Name,PR,DSND,10,0,0\n"
                + "1,2025,10,Early Op,001,00003,00,Early Name,SI,JSND,5,0,0\n";

        EcmcParseResult result = parse(csv);
        Well well = result.findWellById("05-001-00003-00").orElseThrow();
        assertEquals("Late Name", well.getName());
        assertEquals("Late Op", well.getOperator());
        assertEquals(WellStatus.ACTIVE, well.getStatus());
        assertEquals("DSND, JSND", well.getField());

        List<ProductionRecord> history = result.findProductionByWellId(well.getId());
        assertEquals(LocalDate.of(2025, 1, 1), history.get(0).getProductionDate());
        assertEquals(LocalDate.of(2025, 2, 1), history.get(1).getProductionDate());
        assertEquals(0.5, history.get(0).getOilBblPerDay(), 1e-9);
        assertEquals(1.0, history.get(1).getOilBblPerDay(), 1e-9);
    }

    @Test
    void parserAppliesAllNineStatusCodes() {
        Object[][] rows = {
                {"PR", WellStatus.ACTIVE},
                {"AC", WellStatus.ACTIVE},
                {"SI", WellStatus.SHUT_IN},
                {"SO", WellStatus.SHUT_IN},
                {"WO", WellStatus.SHUT_IN},
                {"PA", WellStatus.ABANDONED},
                {"TA", WellStatus.ABANDONED},
                {"AB", WellStatus.ABANDONED},
                {"DG", WellStatus.DRILLING}
        };
        StringBuilder csv = new StringBuilder(HEADER);
        for (int i = 0; i < rows.length; i++) {
            csv.append("1,2024,3,Op,123,")
                    .append(String.format("%05d", i + 1))
                    .append(",00,Well ").append(rows[i][0]).append(',')
                    .append(rows[i][0])
                    .append(",NBRR,0,0,0\n");
        }

        EcmcParseResult result = parse(csv.toString());
        assertEquals(9, result.getWells().size());
        for (int i = 0; i < rows.length; i++) {
            String id = String.format("05-123-%05d-00", i + 1);
            Well well = result.findWellById(id).orElseThrow();
            assertEquals(rows[i][1], well.getStatus(), (String) rows[i][0]);
            assertEquals("Colorado (County 123)", well.getLocation());
        }
    }

    @Test
    void unknownAndBlankStatusCodesFallBackWithoutFailingTheFile() {
        String csv = HEADER
                + "1,2025,1,Op,001,00077,00,Mystery,ZZ,NBRR,0,0,0\n"
                + "1,2025,1,Op,001,00078,00,Blank,,NBRR,0,0,0\n"
                + "1,2025,1,Op,001,00079,00,Literal Null,NULL,NBRR,0,0,0\n";

        EcmcParseResult result = parse(csv);
        assertEquals(WellStatus.SHUT_IN, result.findWellById("05-001-00077-00").orElseThrow().getStatus());
        assertEquals(WellStatus.SHUT_IN, result.findWellById("05-001-00078-00").orElseThrow().getStatus());
        assertEquals(WellStatus.SHUT_IN, result.findWellById("05-001-00079-00").orElseThrow().getStatus());
    }

    @Test
    void byteOrderMarkBeforeTheHeaderIsIgnored() {
        Well well = parse("\uFEFF" + HEADER
                + "6,2025,2,Op,001,00011,00,Bom Well,DG,NBRR,4,2,0\n")
                .findWellById("05-001-00011-00")
                .orElseThrow();
        assertEquals(WellStatus.DRILLING, well.getStatus());
        assertEquals("Bom Well", well.getName());
    }

    @Test
    void headerOnlyFileProducesEmptyResult() {
        EcmcParseResult result = parse(HEADER);
        assertTrue(result.getWells().isEmpty());
        assertTrue(result.getProductionRecords().isEmpty());
    }

    @Test
    void missingRequiredColumnFailsTheFile() {
        DataAccessException ex = assertThrows(DataAccessException.class,
                () -> parse("ReportMonth,ReportYear,DaysProduced\n1,2025,1\n"));
        assertTrue(ex.getMessage().contains("OpName"));
    }

    @Test
    void rejectsMonthOutsideTheCalendarNegativeVolumeAndBlankApi() {
        DataAccessException month = assertThrows(DataAccessException.class, () -> parse(HEADER
                + "13,2025,1,Op,001,00001,00,Bad,PR,DSND,1,1,1\n"));
        assertTrue(month.getMessage().contains("ReportMonth"));

        DataAccessException volume = assertThrows(DataAccessException.class, () -> parse(HEADER
                + "1,2025,1,Op,001,00001,00,Bad,PR,DSND,-5,1,1\n"));
        assertTrue(volume.getMessage().contains("OilProduced"));

        DataAccessException text = assertThrows(DataAccessException.class, () -> parse(HEADER
                + "1,2025,1,Op,001,00001,00,Bad,PR,DSND,abc,1,1\n"));
        assertTrue(text.getMessage().contains("OilProduced"));

        DataAccessException api = assertThrows(DataAccessException.class, () -> parse(HEADER
                + "1,2025,1,Op,,00001,00,Bad,PR,DSND,1,1,1\n"));
        assertTrue(api.getMessage().contains("ApiCountyCode"));
    }

    @Test
    void emptyInputFailsInsteadOfReturningWells() {
        assertThrows(DataAccessException.class, () -> parse(""));
        assertThrows(DataAccessException.class, () -> parse("\n\n"));
    }

    @Test
    void realSampleCollapsesNinetyRowsIntoTwelveWells() throws IOException {
        String text;
        try (InputStream in = EcmcCsvParserTest.class.getResourceAsStream("/ecmc/ecmc_sample.csv")) {
            assertNotNull(in, "classpath fixture /ecmc/ecmc_sample.csv");
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        long dataRows = text.lines().filter(line -> !line.isBlank()).count() - 1;
        assertEquals(90, dataRows);

        EcmcParseResult result = parse(text);
        // N Quebec 1 contributes 24 formation rows and 12 well-months, so 12 rows fold away.
        assertEquals(12, result.getWells().size());
        assertEquals(78, result.getProductionRecords().size());

        Set<String> keys = new HashSet<>();
        for (ProductionRecord record : result.getProductionRecords()) {
            assertTrue(keys.add(record.getWellId() + "|" + record.getProductionDate()));
            assertTrue(Double.isFinite(record.getOilBblPerDay()));
            assertTrue(Double.isFinite(record.getGasMscfPerDay()));
            assertTrue(Double.isFinite(record.getWaterBblPerDay()));
            assertTrue(record.getOilBblPerDay() >= 0);
        }
        for (Well well : result.getWells()) {
            assertNull(well.getCompletionDate());
        }
    }

    @Test
    void realSampleCleansRatesPaddingAndNullGas() {
        EcmcParseResult result = loadSample();

        Well causey10 = result.findWellById("05-001-05242-00").orElseThrow();
        assertEquals("Clifford Causey 10", causey10.getName());
        assertEquals("INVESTMENT EQUIPMENT LLC", causey10.getOperator());
        assertEquals("DSND", causey10.getField());
        assertEquals("Colorado (County 001)", causey10.getLocation());
        assertEquals(WellStatus.ACTIVE, causey10.getStatus());
        assertEquals(12, result.findProductionByWellId(causey10.getId()).size());

        ProductionRecord november = month(result, causey10.getId(), LocalDate.of(2024, 11, 1));
        assertEquals(51.0 / 23.0, november.getOilBblPerDay(), 1e-9);
        assertEquals(0.0, november.getGasMscfPerDay(), 0.0);
        assertEquals(100.0 / 23.0, november.getWaterBblPerDay(), 1e-9);

        ProductionRecord causey20 = month(result, "05-001-05289-00", LocalDate.of(2024, 11, 1));
        assertEquals(340.0 / 23.0, causey20.getOilBblPerDay(), 1e-9);
        assertEquals(120.0 / 23.0, causey20.getGasMscfPerDay(), 1e-9);
        assertEquals(4600.0 / 23.0, causey20.getWaterBblPerDay(), 1e-9);

        // DaysProduced is 0 and the volumes are NULL: the rate must not be NaN.
        ProductionRecord shutIn = month(result, "05-001-05299-00", LocalDate.of(2024, 11, 1));
        assertEquals(0.0, shutIn.getOilBblPerDay(), 0.0);
        assertEquals(0.0, shutIn.getGasMscfPerDay(), 0.0);
        assertEquals(0.0, shutIn.getWaterBblPerDay(), 0.0);
    }

    @Test
    void realSampleUsesLatestStatusAndJoinsQuebecFormations() {
        EcmcParseResult result = loadSample();

        // Clifford Causey 17 is SI in Nov 2024 and PR by Oct 2025. Latest month wins.
        Well causey17 = result.findWellById("05-001-05299-00").orElseThrow();
        assertEquals(WellStatus.ACTIVE, causey17.getStatus());
        assertEquals("JSND", causey17.getField());

        Well quebec = result.findWellById("05-001-06198-00").orElseThrow();
        assertEquals("N Quebec 1", quebec.getName());
        assertEquals("KP KAUFFMAN COMPANY INC", quebec.getOperator());
        assertEquals(WellStatus.ABANDONED, quebec.getStatus());
        assertEquals("CODL, DKTA", quebec.getField());
        assertEquals("Colorado (County 001)", quebec.getLocation());
        List<ProductionRecord> quebecMonths = result.findProductionByWellId(quebec.getId());
        assertEquals(12, quebecMonths.size());
        for (ProductionRecord month : quebecMonths) {
            assertEquals(0.0, month.getOilBblPerDay(), 0.0);
            assertEquals(0.0, month.getGasMscfPerDay(), 0.0);
            assertEquals(0.0, month.getWaterBblPerDay(), 0.0);
        }

        // Simpson A 4 is SI in Nov 2024 and PR in Jun 2025.
        assertEquals(WellStatus.ACTIVE, result.findWellById("05-001-05542-00").orElseThrow().getStatus());
    }

    @Test
    void realSampleMapsEveryStatusCodeAndApiId() {
        EcmcParseResult result = loadSample();

        assertEquals(WellStatus.ACTIVE, result.findWellById("05-001-05242-00").orElseThrow().getStatus());
        assertEquals(WellStatus.ACTIVE, status(result, "05-063-06353-00"));
        assertEquals("Pfaffly 1-12", result.findWellById("05-063-06353-00").orElseThrow().getName());
        assertEquals("NAVEX RESOURCES LLC", result.findWellById("05-063-06353-00").orElseThrow().getOperator());
        assertEquals("Colorado (County 063)", result.findWellById("05-063-06353-00").orElseThrow().getLocation());
        assertEquals(LocalDate.of(2023, 11, 1),
                result.findProductionByWellId("05-063-06353-00").get(0).getProductionDate());

        assertEquals(WellStatus.SHUT_IN, status(result, "05-001-05534-00"));
        assertEquals("SCHNEIDER ENERGY SERVICES INC",
                result.findWellById("05-001-05534-00").orElseThrow().getOperator());
        assertEquals(14, result.findProductionByWellId("05-001-05534-00").size());

        assertEquals(WellStatus.SHUT_IN, status(result, "05-001-10256-00"));
        assertEquals(WellStatus.SHUT_IN, status(result, "05-001-10016-00"));
        assertEquals(WellStatus.ABANDONED, status(result, "05-001-06198-00"));
        assertEquals(WellStatus.ABANDONED, status(result, "05-001-06634-00"));
        assertEquals(WellStatus.ABANDONED, status(result, "05-043-06216-00"));
        assertEquals("Pathfinder 1", result.findWellById("05-043-06216-00").orElseThrow().getName());
        assertEquals("AUSCO PETROLEUM INC", result.findWellById("05-043-06216-00").orElseThrow().getOperator());
        assertEquals("Colorado (County 043)", result.findWellById("05-043-06216-00").orElseThrow().getLocation());
        assertEquals(WellStatus.DRILLING, status(result, "05-001-10104-00"));
        assertEquals("MRTN", result.findWellById("05-063-06353-00").orElseThrow().getField());
    }

    private static WellStatus status(EcmcParseResult result, String wellId) {
        return result.findWellById(wellId).orElseThrow().getStatus();
    }

    private static ProductionRecord month(EcmcParseResult result, String wellId, LocalDate date) {
        return result.findProductionByWellId(wellId).stream()
                .filter(record -> record.getProductionDate().equals(date))
                .findFirst()
                .orElseThrow();
    }

    private static ProductionRecord onlyMonth(EcmcParseResult result) {
        assertEquals(1, result.getProductionRecords().size());
        return result.getProductionRecords().get(0);
    }

    private static EcmcParseResult loadSample() {
        InputStream in = EcmcCsvParserTest.class.getResourceAsStream("/ecmc/ecmc_sample.csv");
        assertNotNull(in, "classpath fixture /ecmc/ecmc_sample.csv");
        return new EcmcCsvParser().parse(in);
    }

    private static EcmcParseResult parse(String csv) {
        return new EcmcCsvParser().parse(new StringReader(csv));
    }
}
