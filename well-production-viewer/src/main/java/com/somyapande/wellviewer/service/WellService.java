package com.somyapande.wellviewer.service;

import com.somyapande.wellviewer.model.ProductionRecord;
import com.somyapande.wellviewer.model.Well;
import com.somyapande.wellviewer.model.WellStatus;
import com.somyapande.wellviewer.repository.ProductionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Application service: filtering and production summaries.
 * <p>
 * Keeps business logic out of Swing panels. Depends only on
 * {@link ProductionRepository}, so CSV today can become JDBC later
 * without changing this class's public API.
 */
public class WellService {

    private static final Logger log = LoggerFactory.getLogger(WellService.class);

    private final ProductionRepository repository;

    public WellService(ProductionRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    /**
     * Returns all wells from the repository.
     */
    public List<Well> getAllWells() {
        List<Well> wells = repository.findAllWells();
        log.debug("Loaded {} wells", wells.size());
        return wells;
    }

    /**
     * Filters wells by optional name substring (case-insensitive) and optional status.
     *
     * @param nameQuery null/blank means no name filter
     * @param status    null means all statuses
     */
    public List<Well> filterWells(String nameQuery, WellStatus status) {
        String needle = nameQuery == null ? "" : nameQuery.trim().toLowerCase(Locale.ROOT);
        return repository.findAllWells().stream()
                .filter(w -> status == null || w.getStatus() == status)
                .filter(w -> needle.isEmpty() || w.getName().toLowerCase(Locale.ROOT).contains(needle))
                .collect(Collectors.toUnmodifiableList());
    }

    public Optional<Well> findWellById(String wellId) {
        return repository.findWellById(wellId);
    }

    /**
     * Production history for a well in chronological order (oldest → newest).
     */
    public List<ProductionRecord> getProductionHistory(String wellId) {
        return repository.findProductionByWellId(wellId);
    }

    /**
     * Averages and latest month for a well. Empty history yields {@link ProductionSummary#empty()}.
     */
    public ProductionSummary summarizeProduction(String wellId) {
        List<ProductionRecord> history = repository.findProductionByWellId(wellId);
        if (history.isEmpty()) {
            return ProductionSummary.empty();
        }

        double oilSum = 0;
        double gasSum = 0;
        double waterSum = 0;
        for (ProductionRecord record : history) {
            oilSum += record.getOilBblPerDay();
            gasSum += record.getGasMscfPerDay();
            waterSum += record.getWaterBblPerDay();
        }
        int n = history.size();
        ProductionRecord latest = history.get(n - 1);
        return new ProductionSummary(
                oilSum / n,
                gasSum / n,
                waterSum / n,
                Optional.of(latest),
                n);
    }
}
