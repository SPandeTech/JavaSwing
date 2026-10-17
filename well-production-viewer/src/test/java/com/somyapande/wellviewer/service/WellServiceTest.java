package com.somyapande.wellviewer.service;

import com.somyapande.wellviewer.model.ProductionRecord;
import com.somyapande.wellviewer.model.Well;
import com.somyapande.wellviewer.model.WellStatus;
import com.somyapande.wellviewer.repository.ProductionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WellServiceTest {

    private WellService service;

    @BeforeEach
    void setUp() {
        List<Well> wells = List.of(
                well("W-1", "Eagle Ford A-1", WellStatus.ACTIVE),
                well("W-2", "Eagle Ford A-2", WellStatus.SHUT_IN),
                well("W-3", "Bakken C-3", WellStatus.ACTIVE),
                well("W-4", "Marcellus E-5", WellStatus.DRILLING));

        Map<String, List<ProductionRecord>> production = Map.of(
                "W-1", List.of(
                        record("W-1", "2024-01-01", 100, 200, 10),
                        record("W-1", "2024-02-01", 200, 400, 20)),
                "W-2", List.of(),
                "W-3", List.of(record("W-3", "2024-03-01", 50, 1000, 5)));

        service = new WellService(new InMemoryRepository(wells, production));
    }

    @Test
    void filterByNameIsCaseInsensitiveSubstring() {
        List<Well> matches = service.filterWells("eagle", null);
        assertEquals(2, matches.size());
        assertTrue(matches.stream().allMatch(w -> w.getName().toLowerCase().contains("eagle")));
    }

    @Test
    void filterByStatus() {
        List<Well> active = service.filterWells(null, WellStatus.ACTIVE);
        assertEquals(2, active.size());
        assertTrue(active.stream().allMatch(w -> w.getStatus() == WellStatus.ACTIVE));
    }

    @Test
    void filterByNameAndStatusCombined() {
        List<Well> matches = service.filterWells("eagle", WellStatus.SHUT_IN);
        assertEquals(1, matches.size());
        assertEquals("W-2", matches.get(0).getId());
    }

    @Test
    void summarizeProductionComputesAveragesAndLatest() {
        ProductionSummary summary = service.summarizeProduction("W-1");

        assertEquals(2, summary.getMonthCount());
        assertEquals(150.0, summary.getAverageOilBblPerDay(), 0.0001);
        assertEquals(300.0, summary.getAverageGasMscfPerDay(), 0.0001);
        assertEquals(15.0, summary.getAverageWaterBblPerDay(), 0.0001);
        assertEquals(LocalDate.of(2024, 2, 1), summary.getLatestRecord().orElseThrow().getProductionDate());
        assertEquals(200.0, summary.getLatestRecord().orElseThrow().getOilBblPerDay(), 0.0001);
    }

    @Test
    void summarizeEmptyProductionHistory() {
        ProductionSummary summary = service.summarizeProduction("W-2");
        assertTrue(summary.isEmpty());
        assertEquals(0, summary.getMonthCount());
        assertTrue(summary.getLatestRecord().isEmpty());
        assertEquals(0.0, summary.getAverageOilBblPerDay(), 0.0);
    }

    @Test
    void blankNameQueryReturnsAllForStatus() {
        assertEquals(4, service.filterWells("  ", null).size());
    }

    private static Well well(String id, String name, WellStatus status) {
        return new Well(id, name, "Field", "Somewhere TX", status, LocalDate.of(2020, 1, 1));
    }

    private static ProductionRecord record(
            String wellId, String date, double oil, double gas, double water) {
        return new ProductionRecord(wellId, LocalDate.parse(date), oil, gas, water);
    }

    /** Tiny test double — not a second production repository product. */
    private static final class InMemoryRepository implements ProductionRepository {
        private final List<Well> wells;
        private final Map<String, List<ProductionRecord>> production;

        private InMemoryRepository(List<Well> wells, Map<String, List<ProductionRecord>> production) {
            this.wells = wells;
            this.production = production.entrySet().stream()
                    .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
        }

        @Override
        public List<Well> findAllWells() {
            return wells;
        }

        @Override
        public Optional<Well> findWellById(String wellId) {
            return wells.stream().filter(w -> w.getId().equals(wellId)).findFirst();
        }

        @Override
        public List<ProductionRecord> findProductionByWellId(String wellId) {
            return production.getOrDefault(wellId, List.of());
        }
    }
}
