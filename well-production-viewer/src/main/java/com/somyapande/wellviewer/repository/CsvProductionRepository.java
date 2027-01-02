package com.somyapande.wellviewer.repository;

import com.somyapande.wellviewer.ecmc.EcmcCsvParser;
import com.somyapande.wellviewer.ecmc.EcmcParseResult;
import com.somyapande.wellviewer.model.ProductionRecord;
import com.somyapande.wellviewer.model.Well;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * CSV-backed {@link ProductionRepository}.
 * <p>
 * Loads Colorado ECMC's {@code 2025_prod_reports_v2.csv}. The published file is
 * about 150 MB, so the classpath ships the official zip
 * ({@code 2025_prod_reports_v2.zip}) and this repository streams the CSV entry
 * through {@link EcmcCsvParser}. Tests can pass the CSV stream directly.
 * <p>
 * Parsing is strict: a malformed row fails the load so bad data is not silently ignored.
 */
public class CsvProductionRepository implements ProductionRepository {

    private static final Logger log = LoggerFactory.getLogger(CsvProductionRepository.class);
    private static final String DEFAULT_ZIP = "/2025_prod_reports_v2.zip";
    static final String CSV_ENTRY = "2025_prod_reports_v2.csv";

    private final List<Well> wells;
    private final Map<String, List<ProductionRecord>> productionByWellId;

    /**
     * Loads wells and production from the bundled 2025 ECMC production report.
     */
    public CsvProductionRepository() {
        this(openBundledReport());
    }

    /**
     * Loads from an ECMC yearly production CSV stream (useful for unit tests).
     * The stream is closed by the parser.
     */
    public CsvProductionRepository(InputStream ecmcCsv) {
        Objects.requireNonNull(ecmcCsv, "ecmcCsv");
        EcmcParseResult parsed = new EcmcCsvParser().parse(ecmcCsv);
        this.wells = parsed.getWells();
        this.productionByWellId = indexProduction(parsed.getProductionRecords());
        log.info("Loaded {} wells and production for {} wells from ECMC CSV",
                wells.size(), productionByWellId.size());
    }

    @Override
    public List<Well> findAllWells() {
        return wells;
    }

    @Override
    public Optional<Well> findWellById(String wellId) {
        if (wellId == null || wellId.isBlank()) {
            return Optional.empty();
        }
        return wells.stream().filter(w -> w.getId().equals(wellId)).findFirst();
    }

    @Override
    public List<ProductionRecord> findProductionByWellId(String wellId) {
        if (wellId == null) {
            return List.of();
        }
        List<ProductionRecord> records = productionByWellId.get(wellId);
        return records == null ? List.of() : records;
    }

    /**
     * Opens the CSV entry inside the bundled zip. The returned stream is positioned
     * on that entry; closing it closes the zip.
     */
    private static InputStream openBundledReport() {
        InputStream zipBytes = CsvProductionRepository.class.getResourceAsStream(DEFAULT_ZIP);
        if (zipBytes == null) {
            throw new DataAccessException("Classpath resource not found: " + DEFAULT_ZIP);
        }
        ZipInputStream zip = new ZipInputStream(zipBytes);
        try {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (CSV_ENTRY.equals(entry.getName())) {
                    return zip;
                }
            }
            zip.close();
            throw new DataAccessException(DEFAULT_ZIP + " does not contain " + CSV_ENTRY);
        } catch (IOException e) {
            try {
                zip.close();
            } catch (IOException closeError) {
                e.addSuppressed(closeError);
            }
            throw new DataAccessException("Failed to read " + DEFAULT_ZIP, e);
        }
    }

    /**
     * Groups already-sorted production rows by well id. Encounter order keeps each
     * well's history oldest month first.
     */
    private static Map<String, List<ProductionRecord>> indexProduction(List<ProductionRecord> records) {
        Map<String, List<ProductionRecord>> byWell = new HashMap<>();
        for (ProductionRecord record : records) {
            byWell.computeIfAbsent(record.getWellId(), id -> new ArrayList<>()).add(record);
        }
        Map<String, List<ProductionRecord>> frozen = new HashMap<>();
        for (Map.Entry<String, List<ProductionRecord>> entry : byWell.entrySet()) {
            frozen.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
        return Collections.unmodifiableMap(frozen);
    }
}
