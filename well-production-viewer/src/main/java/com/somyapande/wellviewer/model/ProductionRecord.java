package com.somyapande.wellviewer.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * One monthly production observation for a well.
 * Rates are daily averages for the month (oil/water in bbl/d, gas in Mscf/d).
 */
public final class ProductionRecord {

    private final String wellId;
    private final LocalDate productionDate;
    private final double oilBblPerDay;
    private final double gasMscfPerDay;
    private final double waterBblPerDay;

    public ProductionRecord(
            String wellId,
            LocalDate productionDate,
            double oilBblPerDay,
            double gasMscfPerDay,
            double waterBblPerDay) {
        this.wellId = Objects.requireNonNull(wellId, "wellId");
        this.productionDate = Objects.requireNonNull(productionDate, "productionDate");
        if (oilBblPerDay < 0 || gasMscfPerDay < 0 || waterBblPerDay < 0) {
            throw new IllegalArgumentException("Production rates cannot be negative");
        }
        this.oilBblPerDay = oilBblPerDay;
        this.gasMscfPerDay = gasMscfPerDay;
        this.waterBblPerDay = waterBblPerDay;
    }

    public String getWellId() {
        return wellId;
    }

    public LocalDate getProductionDate() {
        return productionDate;
    }

    public double getOilBblPerDay() {
        return oilBblPerDay;
    }

    public double getGasMscfPerDay() {
        return gasMscfPerDay;
    }

    public double getWaterBblPerDay() {
        return waterBblPerDay;
    }

    @Override
    public String toString() {
        return "ProductionRecord{wellId='" + wellId + "', date=" + productionDate
                + ", oil=" + oilBblPerDay + ", gas=" + gasMscfPerDay + ", water=" + waterBblPerDay + '}';
    }
}
