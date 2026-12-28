package com.somyapande.wellviewer.ecmc;

import com.somyapande.wellviewer.model.ProductionRecord;
import com.somyapande.wellviewer.model.Well;

import java.util.List;
import java.util.Optional;

/**
 * Wells and monthly rates cleaned from one ECMC production file.
 * <p>
 * Lists are unmodifiable. {@link EcmcCsvParser} sorts wells by API id and
 * production rows by well id, then by date. Completion dates are null.
 */
public final class EcmcParseResult {

    private final List<Well> wells;
    private final List<ProductionRecord> productionRecords;

    public EcmcParseResult(List<Well> wells, List<ProductionRecord> productionRecords) {
        this.wells = List.copyOf(wells);
        this.productionRecords = List.copyOf(productionRecords);
    }

    public List<Well> getWells() {
        return wells;
    }

    public List<ProductionRecord> getProductionRecords() {
        return productionRecords;
    }

    public Optional<Well> findWellById(String wellId) {
        if (wellId == null || wellId.isBlank()) {
            return Optional.empty();
        }
        return wells.stream().filter(well -> well.getId().equals(wellId)).findFirst();
    }

    /**
     * @return that well's months, oldest first, or an empty list when the id is unknown
     */
    public List<ProductionRecord> findProductionByWellId(String wellId) {
        if (wellId == null || wellId.isBlank()) {
            return List.of();
        }
        return productionRecords.stream()
                .filter(record -> record.getWellId().equals(wellId))
                .toList();
    }
}
