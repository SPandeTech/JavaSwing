package com.somyapande.wellviewer.repository;

import com.somyapande.wellviewer.model.ProductionRecord;
import com.somyapande.wellviewer.model.Well;
import com.somyapande.wellviewer.model.WellStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * CSV-backed {@link ProductionRepository}.
 * <p>
 * Loads {@code wells.csv} and {@code production.csv} from the classpath (or from
 * supplied streams in tests). Parsing is intentionally strict: malformed rows
 * fail the load so bad data is not silently ignored.
 * <p>
 * Yearly Colorado ECMC extracts are a different file shape. Use
 * {@link com.somyapande.wellviewer.ecmc.EcmcCsvParser} for those; this loader
 * stays the simple splitter for the bundled sample.
 */
public class CsvProductionRepository implements ProductionRepository {

    private static final Logger log = LoggerFactory.getLogger(CsvProductionRepository.class);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final String DEFAULT_WELLS = "/wells.csv";
    private static final String DEFAULT_PRODUCTION = "/production.csv";

    private final List<Well> wells;
    private final Map<String, List<ProductionRecord>> productionByWellId;

    /**
     * Loads wells and production from the default classpath resources.
     */
    public CsvProductionRepository() {
        this(openResource(DEFAULT_WELLS), openResource(DEFAULT_PRODUCTION));
    }

    /**
     * Loads from caller-provided streams (useful for unit tests with fixtures).
     * Streams are closed by this constructor.
     */
    public CsvProductionRepository(InputStream wellsCsv, InputStream productionCsv) {
        Objects.requireNonNull(wellsCsv, "wellsCsv");
        Objects.requireNonNull(productionCsv, "productionCsv");
        try {
            this.wells = Collections.unmodifiableList(parseWells(wellsCsv));
            this.productionByWellId = Collections.unmodifiableMap(parseProduction(productionCsv));
            log.info("Loaded {} wells and production for {} wells from CSV",
                    wells.size(), productionByWellId.size());
        } catch (IOException e) {
            throw new DataAccessException("Failed to read CSV data", e);
        }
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

    private static InputStream openResource(String path) {
        InputStream in = CsvProductionRepository.class.getResourceAsStream(path);
        if (in == null) {
            throw new DataAccessException("Classpath resource not found: " + path);
        }
        return in;
    }

    private static List<Well> parseWells(InputStream in) throws IOException {
        List<Well> result = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String header = reader.readLine();
            if (header == null) {
                throw new DataAccessException("wells.csv is empty");
            }
            validateHeader(header, List.of("id", "name", "field", "location", "status", "completion_date"), "wells.csv");

            String line;
            int lineNo = 1;
            while ((line = reader.readLine()) != null) {
                lineNo++;
                if (line.isBlank()) {
                    continue;
                }
                String[] cols = splitCsvLine(line);
                if (cols.length != 6) {
                    throw new DataAccessException(
                            "wells.csv line " + lineNo + ": expected 6 columns, found " + cols.length);
                }
                try {
                    Well well = new Well(
                            cols[0].trim(),
                            cols[1].trim(),
                            cols[2].trim(),
                            cols[3].trim(),
                            WellStatus.fromCsv(cols[4]),
                            LocalDate.parse(cols[5].trim(), DATE));
                    result.add(well);
                } catch (IllegalArgumentException | DateTimeParseException e) {
                    throw new DataAccessException(
                            "wells.csv line " + lineNo + ": " + e.getMessage(), e);
                }
            }
        }
        return result;
    }

    private static Map<String, List<ProductionRecord>> parseProduction(InputStream in) throws IOException {
        Map<String, List<ProductionRecord>> byWell = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String header = reader.readLine();
            if (header == null) {
                throw new DataAccessException("production.csv is empty");
            }
            validateHeader(header,
                    List.of("well_id", "production_date", "oil_bbl_d", "gas_mscf_d", "water_bbl_d"),
                    "production.csv");

            String line;
            int lineNo = 1;
            while ((line = reader.readLine()) != null) {
                lineNo++;
                if (line.isBlank()) {
                    continue;
                }
                String[] cols = splitCsvLine(line);
                if (cols.length != 5) {
                    throw new DataAccessException(
                            "production.csv line " + lineNo + ": expected 5 columns, found " + cols.length);
                }
                try {
                    ProductionRecord record = new ProductionRecord(
                            cols[0].trim(),
                            LocalDate.parse(cols[1].trim(), DATE),
                            Double.parseDouble(cols[2].trim()),
                            Double.parseDouble(cols[3].trim()),
                            Double.parseDouble(cols[4].trim()));
                    byWell.computeIfAbsent(record.getWellId(), id -> new ArrayList<>()).add(record);
                } catch (IllegalArgumentException | DateTimeParseException e) {
                    throw new DataAccessException(
                            "production.csv line " + lineNo + ": " + e.getMessage(), e);
                }
            }
        }

        Map<String, List<ProductionRecord>> sorted = new HashMap<>();
        for (Map.Entry<String, List<ProductionRecord>> entry : byWell.entrySet()) {
            List<ProductionRecord> copy = new ArrayList<>(entry.getValue());
            copy.sort(Comparator.comparing(ProductionRecord::getProductionDate));
            sorted.put(entry.getKey(), Collections.unmodifiableList(copy));
        }
        return sorted;
    }

    private static void validateHeader(String headerLine, List<String> expected, String fileName) {
        String[] cols = splitCsvLine(headerLine);
        if (cols.length != expected.size()) {
            throw new DataAccessException(fileName + ": unexpected header column count");
        }
        for (int i = 0; i < expected.size(); i++) {
            if (!expected.get(i).equalsIgnoreCase(cols[i].trim())) {
                throw new DataAccessException(
                        fileName + ": expected header column '" + expected.get(i)
                                + "' but found '" + cols[i].trim() + "'");
            }
        }
    }

    /**
     * Minimal CSV splitter for this project's simple, unquoted fields.
     * Does not support embedded commas inside quotes — keep sample data simple.
     */
    static String[] splitCsvLine(String line) {
        return line.split(",", -1);
    }
}
