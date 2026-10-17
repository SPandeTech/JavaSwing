package com.somyapande.wellviewer.service;

import com.somyapande.wellviewer.model.ProductionRecord;

import java.util.Optional;

/**
 * Aggregated production metrics for a well (averages + latest month).
 * Computed by {@link WellService}; the UI only displays these values.
 */
public final class ProductionSummary {

    private final double averageOilBblPerDay;
    private final double averageGasMscfPerDay;
    private final double averageWaterBblPerDay;
    private final Optional<ProductionRecord> latestRecord;
    private final int monthCount;

    public ProductionSummary(
            double averageOilBblPerDay,
            double averageGasMscfPerDay,
            double averageWaterBblPerDay,
            Optional<ProductionRecord> latestRecord,
            int monthCount) {
        this.averageOilBblPerDay = averageOilBblPerDay;
        this.averageGasMscfPerDay = averageGasMscfPerDay;
        this.averageWaterBblPerDay = averageWaterBblPerDay;
        this.latestRecord = latestRecord == null ? Optional.empty() : latestRecord;
        this.monthCount = monthCount;
    }

    public static ProductionSummary empty() {
        return new ProductionSummary(0, 0, 0, Optional.empty(), 0);
    }

    public double getAverageOilBblPerDay() {
        return averageOilBblPerDay;
    }

    public double getAverageGasMscfPerDay() {
        return averageGasMscfPerDay;
    }

    public double getAverageWaterBblPerDay() {
        return averageWaterBblPerDay;
    }

    public Optional<ProductionRecord> getLatestRecord() {
        return latestRecord;
    }

    public int getMonthCount() {
        return monthCount;
    }

    public boolean isEmpty() {
        return monthCount == 0;
    }
}
